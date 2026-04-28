package com.programminghut.realtime_object

import android.content.Context
import android.graphics.Matrix
import android.util.AttributeSet
import android.widget.ImageView

class AspectRatioImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ImageView(context, attrs, defStyleAttr) {

    private var aspectRatio: Double = 0.0

    fun setAspectRatio(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            aspectRatio = width.toDouble() / height.toDouble()
            configureTransform()
        }
    }

    private fun configureTransform() {
        if (aspectRatio == 0.0 || drawable == null) return
        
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
            // View is wider than image - letterbox (black bars on sides)
            // Scale image to fit height, then center horizontally
            scaleY = viewHeight / drawable!!.intrinsicHeight.toFloat()
            scaleX = scaleY
            val scaledWidth = drawable!!.intrinsicWidth * scaleX
            translateX = (viewWidth - scaledWidth) / 2f
            translateY = 0f
        } else {
            // View is taller than image - pillarbox (black bars on top/bottom)
            // Scale image to fit width, then center vertically
            scaleX = viewWidth / drawable!!.intrinsicWidth.toFloat()
            scaleY = scaleX
            val scaledHeight = drawable!!.intrinsicHeight * scaleY
            translateX = 0f
            translateY = (viewHeight - scaledHeight) / 2f
        }
        
        matrix.setScale(scaleX, scaleY)
        matrix.postTranslate(translateX, translateY)
        
        imageMatrix = matrix
        scaleType = ScaleType.MATRIX
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        configureTransform()
    }
    
    override fun setImageBitmap(bm: android.graphics.Bitmap?) {
        super.setImageBitmap(bm)
        configureTransform()
    }
}