package com.programminghut.realtime_object

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class SplashActivity : AppCompatActivity() {
    
    private val splashTimeOut: Long = 2500 // 2.5 seconds to allow for animations
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Hide system bars for full-screen splash
        hideSystemBars()
        
        setContentView(R.layout.activity_splash)
        
        // Start animations
        startSplashAnimations()
        
        // Navigate to MainActivity after splash timeout
        Handler(Looper.getMainLooper()).postDelayed({
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish()
        }, splashTimeOut)
    }
    
    private fun startSplashAnimations() {
        val splashIcon = findViewById<View>(R.id.splashIcon)
        val splashAppName = findViewById<View>(R.id.splashAppName)
        val splashSubtitle = findViewById<View>(R.id.splashSubtitle)
        val splashProgress = findViewById<View>(R.id.splashProgress)
        val splashVersion = findViewById<View>(R.id.splashVersion)
        
        // Icon animation - scale and fade in
        val iconScaleX = ObjectAnimator.ofFloat(splashIcon, "scaleX", 0.5f, 1.0f)
        val iconScaleY = ObjectAnimator.ofFloat(splashIcon, "scaleY", 0.5f, 1.0f)
        val iconAlpha = ObjectAnimator.ofFloat(splashIcon, "alpha", 0f, 1f)
        
        val iconAnimatorSet = AnimatorSet()
        iconAnimatorSet.playTogether(iconScaleX, iconScaleY, iconAlpha)
        iconAnimatorSet.duration = 800
        iconAnimatorSet.interpolator = DecelerateInterpolator()
        
        // App name animation - slide up and fade in
        val appNameTranslateY = ObjectAnimator.ofFloat(splashAppName, "translationY", 50f, 0f)
        val appNameAlpha = ObjectAnimator.ofFloat(splashAppName, "alpha", 0f, 1f)
        
        val appNameAnimatorSet = AnimatorSet()
        appNameAnimatorSet.playTogether(appNameTranslateY, appNameAlpha)
        appNameAnimatorSet.duration = 600
        appNameAnimatorSet.startDelay = 200
        appNameAnimatorSet.interpolator = DecelerateInterpolator()
        
        // Subtitle animation - slide up and fade in
        val subtitleTranslateY = ObjectAnimator.ofFloat(splashSubtitle, "translationY", 30f, 0f)
        val subtitleAlpha = ObjectAnimator.ofFloat(splashSubtitle, "alpha", 0f, 1f)
        
        val subtitleAnimatorSet = AnimatorSet()
        subtitleAnimatorSet.playTogether(subtitleTranslateY, subtitleAlpha)
        subtitleAnimatorSet.duration = 600
        subtitleAnimatorSet.startDelay = 400
        subtitleAnimatorSet.interpolator = DecelerateInterpolator()
        
        // Progress bar animation - fade in
        val progressAlpha = ObjectAnimator.ofFloat(splashProgress, "alpha", 0f, 0.7f)
        progressAlpha.duration = 500
        progressAlpha.startDelay = 800
        progressAlpha.interpolator = AccelerateDecelerateInterpolator()
        
        // Version text animation - fade in
        val versionAlpha = ObjectAnimator.ofFloat(splashVersion, "alpha", 0f, 0.6f)
        versionAlpha.duration = 500
        versionAlpha.startDelay = 1000
        versionAlpha.interpolator = AccelerateDecelerateInterpolator()
        
        // Start all animations
        iconAnimatorSet.start()
        appNameAnimatorSet.start()
        subtitleAnimatorSet.start()
        progressAlpha.start()
        versionAlpha.start()
    }
    
    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val insetsController = WindowInsetsControllerCompat(window, window.decorView)
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
    
    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }
}
