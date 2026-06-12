package main

import (
	"crypto/ecdsa"
	"crypto/rand"
	"crypto/sha256"
	"crypto/x509"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"encoding/pem"
	"embed"
	"fmt"
	"html/template"
	"io"
	"log"
	"net/http"
	"net/url"
	"os"
	"strings"
	"sync"
	"time"

	"github.com/google/uuid"
	"github.com/lestrrat-go/jwx/v2/jwa"
	"github.com/lestrrat-go/jwx/v2/jwe"
	"github.com/lestrrat-go/jwx/v2/jws"
	"github.com/lestrrat-go/jwx/v2/jwt"

	"github.com/joho/godotenv"
)

//go:embed index.html
var htmlFS embed.FS

// ---------------------------------------------------------------------------
// Config
// ---------------------------------------------------------------------------

type Config struct {
	Port             int
	ISSOAuthURL      string
	RedirectURI      string
	RPClientID       string
	ISSOAudienceURL  string
	KID              string
	RefLink          string
	BaseApiURL       string
	AppLink          string
	Secret           string
	ISSORevokeURL    string
	EncRPPrivateKey  string
	SignRPPrivateKey string
}

func loadConfig() *Config {
	godotenv.Load()

	cfg := &Config{
		Port:             envInt("PORT", 9001),
		ISSOAuthURL:      os.Getenv("ISSO_AUTH_URL"),
		RedirectURI:      os.Getenv("REDIRECT_URI"),
		RPClientID:       os.Getenv("RP_CLIENT_ID"),
		ISSOAudienceURL:  os.Getenv("ISSO_AUDIENCE_URL"),
		KID:              os.Getenv("KID"),
		RefLink:          os.Getenv("REF_LINK"),
		BaseApiURL:       os.Getenv("BASE_API_URL"),
		AppLink:          envStr("APP_LINK", "http://localhost:"+os.Getenv("PORT")+"/result"),
		Secret:           envStr("SECRET", "dev-secret"),
		ISSORevokeURL:    os.Getenv("ISSO_REVOKE_URL"),
		EncRPPrivateKey:  os.Getenv("ENC_RP_PRIVATE_KEY"),
		SignRPPrivateKey: os.Getenv("SIGN_RP_PRIVATE_KEY"),
	}
	return cfg
}

func envInt(key string, def int) int {
	v := os.Getenv(key)
	if v == "" {
		return def
	}
	var n int
	fmt.Sscanf(v, "%d", &n)
	return n
}

func envStr(key, def string) string {
	v := os.Getenv(key)
	if v == "" {
		return def
	}
	return v
}

// ---------------------------------------------------------------------------
// In-memory session store
// ---------------------------------------------------------------------------

type Session struct {
	State        string
	CodeVerifier string
	Result       map[string]interface{}
	ExpiresAt    time.Time
}

type SessionStore struct {
	mu       sync.RWMutex
	sessions map[string]*Session
}

func NewSessionStore() *SessionStore {
	s := &SessionStore{
		sessions: make(map[string]*Session),
	}
	go s.cleanupLoop()
	return s
}

func (s *SessionStore) Set(key string, sess *Session, ttl time.Duration) {
	s.mu.Lock()
	sess.ExpiresAt = time.Now().Add(ttl)
	s.sessions[key] = sess
	s.mu.Unlock()
}

func (s *SessionStore) Get(key string) (*Session, bool) {
	s.mu.RLock()
	defer s.mu.RUnlock()
	sess, ok := s.sessions[key]
	if !ok || time.Now().After(sess.ExpiresAt) {
		return nil, false
	}
	return sess, true
}

func (s *SessionStore) Delete(key string) {
	s.mu.Lock()
	delete(s.sessions, key)
	s.mu.Unlock()
}

func (s *SessionStore) cleanupLoop() {
	for {
		time.Sleep(time.Minute)
		s.mu.Lock()
		now := time.Now()
		for k, v := range s.sessions {
			if now.After(v.ExpiresAt) {
				delete(s.sessions, k)
			}
		}
		s.mu.Unlock()
	}
}

// ---------------------------------------------------------------------------
// PKCE + State helpers
// ---------------------------------------------------------------------------

func generateState() (string, error) {
	b := make([]byte, 16)
	if _, err := rand.Read(b); err != nil {
		return "", err
	}
	h := sha256.Sum256([]byte(hex.EncodeToString(b)))
	return hex.EncodeToString(h[:]), nil
}

func generateCode() (verifier string, challenge string, err error) {
	b := make([]byte, 32)
	if _, err = rand.Read(b); err != nil {
		return "", "", err
	}
	verifier = hex.EncodeToString(b)
	h := sha256.Sum256([]byte(verifier))
	challenge = base64.StdEncoding.EncodeToString(h[:])
	challenge = strings.ReplaceAll(challenge, "=", "")
	challenge = strings.ReplaceAll(challenge, "+", "-")
	challenge = strings.ReplaceAll(challenge, "/", "_")
	return verifier, challenge, nil
}

// ---------------------------------------------------------------------------
// Client Assertion JWT (ES512)
// ---------------------------------------------------------------------------

func createClientAssertionJWT(clientID, privateKeyPEM, audienceURL, kid string) (string, error) {
	block, _ := pem.Decode([]byte(privateKeyPEM))
	if block == nil {
		return "", fmt.Errorf("failed to decode PEM block")
	}

	key, err := x509.ParsePKCS8PrivateKey(block.Bytes)
	if err != nil {
		return "", fmt.Errorf("failed to parse PKCS8 private key: %w", err)
	}

	ecKey, ok := key.(*ecdsa.PrivateKey)
	if !ok {
		return "", fmt.Errorf("private key is not ECDSA")
	}

	now := time.Now()
	tok := jwt.New()
	tok.Set(jwt.IssuerKey, clientID)
	tok.Set(jwt.SubjectKey, clientID)
	tok.Set(jwt.AudienceKey, []string{audienceURL})
	tok.Set(jwt.ExpirationKey, now.Add(60*time.Second).Unix())
	tok.Set(jwt.IssuedAtKey, now.Unix())
	tok.Set(jwt.JwtIDKey, uuid.New().String())

	hdrs := jws.NewHeaders()
	hdrs.Set("kid", kid)

	signed, err := jwt.Sign(tok, jwt.WithKey(jwa.ES512, ecKey, jws.WithProtectedHeaders(hdrs)))
	if err != nil {
		return "", fmt.Errorf("failed to sign JWT: %w", err)
	}
	return string(signed), nil
}

// ---------------------------------------------------------------------------
// JWE Decryption
// ---------------------------------------------------------------------------

func decryptJWE(encryptedToken string, base64PrivateKey string) (string, error) {
	if base64PrivateKey == "" {
		return "", fmt.Errorf("ENC_RP_PRIVATE_KEY is not set")
	}

	decoded, err := base64.StdEncoding.DecodeString(base64PrivateKey)
	if err != nil {
		return "", fmt.Errorf("failed to decode base64 private key: %w", err)
	}

	block, _ := pem.Decode(decoded)
	if block == nil {
		return "", fmt.Errorf("failed to decode PEM block")
	}

	key, err := x509.ParsePKCS8PrivateKey(block.Bytes)
	if err != nil {
		return "", fmt.Errorf("failed to parse PKCS8 private key: %w", err)
	}

	ecKey, ok := key.(*ecdsa.PrivateKey)
	if !ok {
		return "", fmt.Errorf("private key is not ECDSA")
	}

	jwkKey, err := jwe.Decrypt([]byte(encryptedToken), jwe.WithKey(jwa.ECDH_ES_A256KW, ecKey))
	if err != nil {
		return "", fmt.Errorf("failed to decrypt JWE: %w", err)
	}
	return string(jwkKey), nil
}

// ---------------------------------------------------------------------------
// Session JWT (HS512 HMAC)
// ---------------------------------------------------------------------------

func signSessionToken(sessionID, secret string) (string, error) {
	tok := jwt.New()
	tok.Set(jwt.IssuedAtKey, time.Now())
	tok.Set(jwt.AudienceKey, []string{"sso"})
	tok.Set(jwt.ExpirationKey, time.Now().Add(15*time.Minute))
	tok.Set(jwt.JwtIDKey, sessionID)
	tok.Set("type", "at")

	signed, err := jwt.Sign(tok, jwt.WithKey(jwa.HS512, []byte(secret)))
	if err != nil {
		return "", err
	}
	return string(signed), nil
}

// ---------------------------------------------------------------------------
// App
// ---------------------------------------------------------------------------

type App struct {
	cfg  *Config
	store *SessionStore
}

// ---------------------------------------------------------------------------
// Handlers
// ---------------------------------------------------------------------------

func (a *App) handleIndex(w http.ResponseWriter, r *http.Request) {
	tmpl, err := template.ParseFS(htmlFS, "index.html")
	if err != nil {
		http.Error(w, err.Error(), 500)
		return
	}
	tmpl.Execute(w, nil)
}

func (a *App) handleAuth(w http.ResponseWriter, r *http.Request) {
	mode := r.URL.Query().Get("mode")
	if mode == "" {
		mode = "identify"
	}

	scope := "openid offline_access"
	switch mode {
	case "secure":
		scope += " act:secure_verify nik name dob email phone peruri_id"
	case "easy":
		scope += " act:easy_verify nik name dob email phone peruri_id"
	default:
		scope += " act:identify nik name dob email phone peruri_id"
	}

	sessionID := uuid.New().String()
	state, err := generateState()
	if err != nil {
		http.Error(w, "failed to generate state: "+err.Error(), 500)
		return
	}

	verifier, challenge, err := generateCode()
	if err != nil {
		http.Error(w, "failed to generate PKCE: "+err.Error(), 500)
		return
	}

	sess := &Session{
		State:        state,
		CodeVerifier: verifier,
	}
	a.store.Set(sessionID, sess, 15*time.Minute)
	a.store.Set(state, sess, 15*time.Minute)

	token, err := signSessionToken(sessionID, a.cfg.Secret)
	if err != nil {
		http.Error(w, "failed to sign token: "+err.Error(), 500)
		return
	}

	authURL, err := url.Parse(a.cfg.ISSOAuthURL)
	if err != nil {
		http.Error(w, "invalid ISSO_AUTH_URL: "+err.Error(), 500)
		return
	}
	q := authURL.Query()
	q.Set("client_id", a.cfg.RPClientID)
	q.Set("redirect_uri", a.cfg.RedirectURI)
	q.Set("response_type", "code")
	q.Set("state", state)
	q.Set("scope", scope)
	q.Set("code_challenge_method", "S256")
	q.Set("code_challenge", challenge)
	q.Set("ref_link", a.cfg.RefLink)
	authURL.RawQuery = q.Encode()

	w.Header().Set("Content-Type", "application/json")
	json.NewEncoder(w).Encode(map[string]string{
		"auth_url":    authURL.String(),
		"session_id":  sessionID,
		"state":       state,
		"token":       token,
	})
}

func (a *App) handleCallback(w http.ResponseWriter, r *http.Request) {
	code := r.URL.Query().Get("code")
	state := r.URL.Query().Get("state")
	scope := r.URL.Query().Get("scope")

	if code == "" || state == "" {
		http.Error(w, "missing code or state", http.StatusBadRequest)
		return
	}

	sess, ok := a.store.Get(state)
	if !ok {
		http.Error(w, "invalid or expired state", http.StatusBadRequest)
		return
	}

	// Decode signing private key and create client assertion JWT
	decoded, err := base64.StdEncoding.DecodeString(a.cfg.SignRPPrivateKey)
	if err != nil {
		http.Error(w, "failed to decode signing key: "+err.Error(), 500)
		return
	}
	privKeyPEM := string(decoded)

	assertion, err := createClientAssertionJWT(a.cfg.RPClientID, privKeyPEM, a.cfg.ISSOAudienceURL, a.cfg.KID)
	if err != nil {
		http.Error(w, "failed to create client assertion: "+err.Error(), 500)
		return
	}

	// Exchange code for tokens
	tokenURL := a.cfg.BaseApiURL + "/sso/oauth2/token"
	form := url.Values{
		"code":                  {code},
		"scope":                 {scope},
		"grant_type":            {"authorization_code"},
		"redirect_uri":          {a.cfg.RedirectURI},
		"client_id":             {a.cfg.RPClientID},
		"code_verifier":         {sess.CodeVerifier},
		"client_assertion_type": {"urn:ietf:params:oauth:client-assertion-type:jwt-bearer"},
		"client_assertion":      {assertion},
	}

	resp, err := http.PostForm(tokenURL, form)
	if err != nil {
		http.Error(w, "token exchange failed: "+err.Error(), 502)
		return
	}
	defer resp.Body.Close()

	body, err := io.ReadAll(resp.Body)
	if err != nil {
		http.Error(w, "failed to read token response: "+err.Error(), 502)
		return
	}

	if resp.StatusCode != 200 {
		http.Error(w, fmt.Sprintf("token endpoint returned %d: %s", resp.StatusCode, string(body)), 502)
		return
	}

	var tokens struct {
		Enc          bool   `json:"enc"`
		IDToken      string `json:"id_token"`
		AccessToken  string `json:"access_token"`
		RefreshToken string `json:"refresh_token"`
	}
	if err := json.Unmarshal(body, &tokens); err != nil {
		http.Error(w, "failed to parse token response: "+err.Error(), 500)
		return
	}

	idToken := tokens.IDToken

	// Decrypt JWE if encrypted
	if tokens.Enc && idToken != "" {
		decrypted, err := decryptJWE(idToken, a.cfg.EncRPPrivateKey)
		if err != nil {
			log.Printf("[Callback] failed to decrypt ID token: %v", err)
			http.Error(w, "failed to decrypt ID token: "+err.Error(), 500)
			return
		}
		idToken = decrypted
	}

	// Parse ID token claims (insecurely, just to extract data)
	_, err = jwt.ParseInsecure([]byte(idToken))
	if err != nil {
		log.Printf("[Callback] failed to parse ID token: %v", err)
		http.Error(w, "failed to parse ID token: "+err.Error(), 500)
		return
	}

	// Extract claims by decoding the payload part of the JWT
	var result map[string]interface{}
	parts := strings.Split(idToken, ".")
	if len(parts) >= 2 {
		payload, err := base64.RawStdEncoding.DecodeString(parts[1])
		if err != nil {
			base64.RawURLEncoding.DecodeString(parts[1])
		}
		if len(payload) > 0 {
			json.Unmarshal(payload, &result)
		}
	}
	if result == nil {
		result = make(map[string]interface{})
	}

	// Check for encrypted_data claim
	if encData, ok := result["encrypted_data"].(string); ok && encData != "" {
		decrypted, err := decryptJWE(encData, a.cfg.EncRPPrivateKey)
		if err != nil {
			log.Printf("[Callback] failed to decrypt encrypted_data: %v", err)
		} else {
			var decResult map[string]interface{}
			if err := json.Unmarshal([]byte(decrypted), &decResult); err == nil {
				result = decResult
			}
		}
	}

	result["access_token"] = tokens.AccessToken
	result["refresh_token"] = tokens.RefreshToken

	// Find session ID from state
	sess.Result = result

	// Redirect to result page
	redirectURL := fmt.Sprintf("%s?state=%s", a.cfg.AppLink, state)
	http.Redirect(w, r, redirectURL, http.StatusFound)
}

func (a *App) handleResult(w http.ResponseWriter, r *http.Request) {
	state := r.URL.Query().Get("state")
	if state == "" {
		http.Error(w, "missing state parameter", http.StatusBadRequest)
		return
	}

	sess, ok := a.store.Get(state)
	if !ok {
		http.Error(w, "session not found or expired", http.StatusNotFound)
		return
	}

	w.Header().Set("Content-Type", "application/json")
	json.NewEncoder(w).Encode(sess.Result)
}

// handleAuthMobile — used by Android example app (GET /api/sso/auth)
func (a *App) handleAuthMobile(w http.ResponseWriter, r *http.Request) {
	mode := r.URL.Query().Get("mode")
	if mode == "" {
		mode = "identify"
	}

	scope := "openid offline_access"
	switch mode {
	case "secure":
		scope += " act:secure_verify nik name dob email phone peruri_id"
	case "easy":
		scope += " act:easy_verify nik name dob email phone peruri_id"
	default:
		scope += " act:identify nik name dob email phone peruri_id"
	}

	sessionID := uuid.New().String()
	state, err := generateState()
	if err != nil {
		http.Error(w, "failed to generate state: "+err.Error(), 500)
		return
	}

	verifier, challenge, err := generateCode()
	if err != nil {
		http.Error(w, "failed to generate PKCE: "+err.Error(), 500)
		return
	}

	sess := &Session{
		State:        state,
		CodeVerifier: verifier,
	}
	a.store.Set(sessionID, sess, 15*time.Minute)
	a.store.Set(state, sess, 15*time.Minute)

	token, err := signSessionToken(sessionID, a.cfg.Secret)
	if err != nil {
		http.Error(w, "failed to sign token: "+err.Error(), 500)
		return
	}

	authURL, err := url.Parse(a.cfg.ISSOAuthURL)
	if err != nil {
		http.Error(w, "invalid ISSO_AUTH_URL: "+err.Error(), 500)
		return
	}
	q := authURL.Query()
	q.Set("client_id", a.cfg.RPClientID)
	q.Set("redirect_uri", a.cfg.RedirectURI)
	q.Set("response_type", "code")
	q.Set("state", state)
	q.Set("scope", scope)
	q.Set("code_challenge_method", "S256")
	q.Set("code_challenge", challenge)
	q.Set("ref_link", a.cfg.RefLink)
	authURL.RawQuery = q.Encode()

	w.Header().Set("Content-Type", "application/json")
	json.NewEncoder(w).Encode(map[string]string{
		"auth_url":   authURL.String(),
		"session_id": sessionID,
		"state":      state,
		"token":      token,
	})
}

// handleResultBySessionID — used by Android example app (GET /api/sso/result/{sessionId})
func (a *App) handleResultBySessionID(w http.ResponseWriter, r *http.Request) {
	sessionID := r.PathValue("sessionId")
	if sessionID == "" {
		http.Error(w, "missing sessionId in path", http.StatusBadRequest)
		return
	}

	sess, ok := a.store.Get(sessionID)
	if !ok {
		http.Error(w, "session not found or expired", http.StatusNotFound)
		return
	}

	w.Header().Set("Content-Type", "application/json")
	json.NewEncoder(w).Encode(sess.Result)
}

func (a *App) handleLogout(w http.ResponseWriter, r *http.Request) {
	state := r.URL.Query().Get("state")
	if state == "" {
		http.Redirect(w, r, "/", http.StatusFound)
		return
	}

	sess, ok := a.store.Get(state)
	if ok && sess.Result != nil {
		if accessToken, _ := sess.Result["access_token"].(string); accessToken != "" {
			a.revokeToken(accessToken)
		}
	}

	a.store.Delete(state)
	http.Redirect(w, r, "/", http.StatusFound)
}

func (a *App) revokeToken(accessToken string) {
	if a.cfg.ISSORevokeURL == "" || a.cfg.SignRPPrivateKey == "" {
		return
	}

	decoded, err := base64.StdEncoding.DecodeString(a.cfg.SignRPPrivateKey)
	if err != nil {
		return
	}

	assertion, err := createClientAssertionJWT(a.cfg.RPClientID, string(decoded), a.cfg.ISSOAudienceURL, a.cfg.KID)
	if err != nil {
		return
	}

	form := url.Values{
		"token":                  {accessToken},
		"client_id":              {a.cfg.RPClientID},
		"client_assertion_type":  {"urn:ietf:params:oauth:client-assertion-type:jwt-bearer"},
		"client_assertion":       {assertion},
	}

	resp, err := http.PostForm(a.cfg.ISSORevokeURL, form)
	if err != nil {
		log.Printf("[Logout] revoke request failed: %v", err)
		return
	}
	defer resp.Body.Close()

	if resp.StatusCode != 200 {
		log.Printf("[Logout] revoke returned status %d", resp.StatusCode)
	}
}

// ---------------------------------------------------------------------------
// Main
// ---------------------------------------------------------------------------

func main() {
	cfg := loadConfig()
	store := NewSessionStore()
	app := &App{cfg: cfg, store: store}

	mux := http.NewServeMux()
	mux.HandleFunc("GET /", app.handleIndex)
	mux.HandleFunc("GET /auth", app.handleAuth)
	mux.HandleFunc("GET /logout", app.handleLogout)
	mux.HandleFunc("GET /api/sso/callback", app.handleCallback)
	mux.HandleFunc("GET /api/sso/result", app.handleResult)
	// Android example endpoints
	mux.HandleFunc("GET /api/sso/auth", app.handleAuthMobile)
	mux.HandleFunc("GET /api/sso/result/{sessionId}", app.handleResultBySessionID)

	addr := fmt.Sprintf(":%d", cfg.Port)
	log.Printf("Peruri-ID RP Example server listening on %s", addr)
	log.Fatal(http.ListenAndServe(addr, mux))
}
