package com.example

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

// Google Official Test IDs (App Live hole real AdMob ID diye replace korben)
const val TEST_BANNER_AD_ID = "ca-app-pub-3940256099942544/6300978111"
const val TEST_REWARDED_AD_ID = "ca-app-pub-3940256099942544/5224354917"

@Composable
fun BannerAdView(modifier: Modifier = Modifier) {
  AndroidView(
    modifier = modifier.fillMaxWidth(),
    factory = { context ->
      AdView(context).apply {
        setAdSize(AdSize.BANNER)
        adUnitId = TEST_BANNER_AD_ID
        loadAd(AdRequest.Builder().build())
      }
    },
  )
}

object RewardedAdHelper {
  private var rewardedAd: RewardedAd? = null

  fun load(context: Context) {
    RewardedAd.load(
      context,
      TEST_REWARDED_AD_ID,
      AdRequest.Builder().build(),
      object : RewardedAdLoadCallback() {
        override fun onAdLoaded(ad: RewardedAd) {
          rewardedAd = ad
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          rewardedAd = null
        }
      },
    )
  }

  fun show(
    activity: Activity,
    onRewardEarned: () -> Unit,
    onNotReady: () -> Unit = {},
  ) {
    val ad = rewardedAd
    if (ad != null) {
      ad.show(activity) {
        onRewardEarned()
        rewardedAd = null
        load(activity) // Next time-er jonno abar preload
      }
    } else {
      onNotReady()
      load(activity)
    }
  }
}
