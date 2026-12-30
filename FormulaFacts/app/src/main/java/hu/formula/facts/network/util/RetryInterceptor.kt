package hu.formula.facts.network.util

import okhttp3.Interceptor
import okhttp3.Response

class RetryInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var response = chain.proceed(chain.request())
        var retries = 0
        while (response.code == TOO_MANY_REQUESTS && retries < MAX_RETRIES && !chain.call().isCanceled()) {
            val seconds = response.header("Retry-After")?.toLongOrNull()?.coerceIn(0, MAX_WAIT_SECONDS) ?: 1
            response.close()
            Thread.sleep(seconds * 1000)
            response = chain.proceed(chain.request())
            retries++
        }
        return response
    }

    private companion object {
        const val TOO_MANY_REQUESTS = 429
        const val MAX_RETRIES = 5
        const val MAX_WAIT_SECONDS = 5L
    }
}
