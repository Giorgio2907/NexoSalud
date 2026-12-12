package pe.edu.unmsm.nexosalud.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import pe.edu.unmsm.nexosalud.BuildConfig
import pe.edu.unmsm.nexosalud.data.remote.AlmacenToken
import pe.edu.unmsm.nexosalud.data.remote.HttpClienteFormat
import pe.edu.unmsm.nexosalud.data.remote.KtorServidorApi
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RedModule {

    // Crea el cliente HTTP (HTTP solo se permite en debug)
    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient =
        HttpClienteFormat.crear(CIO.create(), permitirHttp = BuildConfig.DEBUG)

    // Crea el cliente de la API del servidor
    @Provides
    @Singleton
    fun provideServidorApi(client: HttpClient, almacen: AlmacenToken): ServidorApi =
        KtorServidorApi(client, almacen)
}
