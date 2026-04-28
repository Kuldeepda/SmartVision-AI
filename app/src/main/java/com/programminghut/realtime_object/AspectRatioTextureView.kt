package com.programminghut.realtime_object

import android.content.Context
import android.graphics.Matrix
import android.util.AttributeSet
import android.util.Size
import android.view.TextureView

class AspectRatioTextureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : TextureView(context, attrs, defStyleAttr) {

    private var aspectRatio: Double = 0.0

    fun setAspectRatio(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            aspectRatio = width.toDouble() / height.toDouble()
            configureTransform()
        }
    }

    private fun configureTransform() {
        if (aspectRatio == 0.0) return
        
        val matrix = Matrix()
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        
        if (viewWidth == 0f || viewHeight == 0f) return
        
        val viewAspectRatio = viewWidth / viewHeight
        
        val scaleX: Float
        val scaleY: Float
        val translateX: Float
        val translateY: Float
        
        if (viewAspectRatio > aspectRatio) {
            // View is wider than camera preview - letterbox (black bars on sides)
            // Scale to fit height, then center horizontally
            scaleY = 1.0f
            scaleX = (viewHeight * aspectRatio.toFloat()) / viewWidth
            translateX = (viewWidth - viewWidth * scaleX) / 2f
            translateY = 0f
        } else {
            // View is taller than camera preview - pillarbox (black bars on top/bottom)
            // Scale to fit width, then center vertically
            scaleX = 1.0f
            scaleY = viewWidth / (viewHeight * aspectRatio.toFloat())
            translateX = 0f
            translateY = (viewHeight - viewHeight * scaleY) / 2f
        }
        
        matrix.setScale(scaleX, scaleY)
        matrix.postTranslate(translateX, translateY)
        
        setTransform(matrix)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        configureTransform()
    }
}
