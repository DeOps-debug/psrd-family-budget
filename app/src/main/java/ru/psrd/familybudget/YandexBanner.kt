package ru.psrd.familybudget

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.yandex.mobile.ads.banner.BannerAdSize
import com.yandex.mobile.ads.banner.BannerAdView
import com.yandex.mobile.ads.banner.BannerAdEventListener
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import kotlin.math.roundToInt

@Composable
fun YandexBanner() {
    val context = LocalContext.current
    val banner = remember(context) { BannerAdView(context) }
    AndroidView(
        factory = {
            val metrics = context.resources.displayMetrics
            val widthDp = (metrics.widthPixels / metrics.density).roundToInt()
            banner.setAdSize(BannerAdSize.sticky(context, widthDp))
            banner.setBannerAdEventListener(object : BannerAdEventListener {
                override fun onAdLoaded() = Unit
                override fun onAdFailedToLoad(adRequestError: AdRequestError) = Unit
                override fun onAdClicked() = Unit
                override fun onImpression(impressionData: ImpressionData?) = Unit
            })
            banner.loadAd(AdRequest.Builder(BuildConfig.YANDEX_AD_UNIT_ID).build())
            banner
        },
        modifier = Modifier.fillMaxWidth().wrapContentHeight()
    )
    DisposableEffect(banner) {
        onDispose { banner.destroy() }
    }
}
