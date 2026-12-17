package com.vivi.browser.feature.browser

import com.vivi.browser.adblock.AdblockEngine
import com.vivi.browser.download.DownloadHelper
import com.vivi.browser.inject.InjectPipeline
import com.vivi.browser.rules.SiteRuleEngine
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent

@EntryPoint
@InstallIn(ActivityComponent::class)
interface BrowserDependencies {
    fun adblockEngine(): AdblockEngine
    fun injectPipeline(): InjectPipeline
    fun siteRuleEngine(): SiteRuleEngine
    fun downloadHelper(): DownloadHelper
}