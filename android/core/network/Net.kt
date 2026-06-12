package id.peruri.client.peruriid.core.network

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import id.peruri.client.peruriid.core.SsoConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

object Net {

    private lateinit var retrofitInstance: Retrofit

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    fun init(context: Context) {
        if (::retrofitInstance.isInitialized) return

        val headerProvider = NetSessionManager(context)
        val authInterceptor = NetAuthInterceptor(context, headerProvider)

        val client = OkHttpClient.Builder()
            .retryOnConnectionFailure(true)
            .addInterceptor(authInterceptor)
            .build()

        retrofitInstance = Retrofit.Builder()
            .baseUrl(SsoConfig.baseUrlAuth)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    private val retrofit: Retrofit
        get() = check(::retrofitInstance.isInitialized) {
            "Network belum di-init. Panggil Net.init(context) dulu di Application.onCreate()."
        }.let { retrofitInstance }

    fun <T> mainService(clazz: Class<T>): T = retrofit.create(clazz)
}