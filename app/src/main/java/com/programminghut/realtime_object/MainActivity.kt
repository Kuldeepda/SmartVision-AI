package com.programminghut.realtime_object

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.programminghut.realtime_object.ml.SsdMobilenetV11Metadata1
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp

class MainActivity : AppCompatActivity() {

    lateinit var labels:List<String>
    var colors = listOf<Int>(
        Color.BLUE, Color.GREEN, Color.RED, Color.CYAN, Color.GRAY, Color.BLACK,
        Color.DKGRAY, Color.MAGENTA, Color.YELLOW, Color.RED)
    val paint = Paint()
    lateinit var imageProcessor: ImageProcessor
    lateinit var bitmap:Bitmap
    lateinit var imageView: ImageView
    lateinit var uploadedImageView: AspectRatioImageView
    lateinit var cameraDevice: CameraDevice
    lateinit var handler: Handler
    lateinit var cameraManager: CameraManager
    lateinit var textureView: TextureView
    lateinit var model:SsdMobilenetV11Metadata1
    
    // YOLOv5 detector for image uploads
    private lateinit var yolov5Detector: Yolov5TFLiteDetector
    
    // Camera preview aspect ratio handling
    private var previewSize: Size? = null
    private var displaySize: Size? = null
    
    // UI Elements
    private lateinit var statusText: TextView
    private lateinit var fpsText: TextView
    private lateinit var flashButton: ImageButton
    private lateinit var cameraSwitchButton: ImageButton
    private lateinit var settingsButton: ImageButton
    private lateinit var imageUploadButton: ImageButton
    
    // FPS Tracking
    private var frameCount = 0
    private var lastFpsTime = System.currentTimeMillis()
    private var currentFps = 0
    
    // Camera switching
    private var currentCameraId = "0" // Default to back camera
    private var isFlashOn = false
    
    // Camera capture session
    private var captureSession: CameraCaptureSession? = null
    private var captureRequestBuilder: android.hardware.camera2.CaptureRequest.Builder? = null
    
    // Image picker launcher
    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { selectedImageUri ->
            processSelectedImage(selectedImageUri)
        }
    }
    
    // Camera state preservation
    private var isShowingUploadedImage = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Enable full-screen immersive mode
        enableFullScreen()
        
        setContentView(R.layout.activity_main)
        get_permission()

        labels = FileUtil.loadLabels(this, "labels.txt")
        imageProcessor = ImageProcessor.Builder().add(ResizeOp(300, 300, ResizeOp.ResizeMethod.BILINEAR)).build()
        model = SsdMobilenetV11Metadata1.newInstance(this)
        
        // Initialize YOLOv5 detector for image uploads
        yolov5Detector = Yolov5TFLiteDetector()
        yolov5Detector.setModelFile("yolov5s-fp16.tflite")
        yolov5Detector.initialModel(this)
        
        val handlerThread = HandlerThread("videoThread")
        handlerThread.start()
        handler = Handler(handlerThread.looper)

        imageView = findViewById(R.id.imageView)
        uploadedImageView = findViewById(R.id.uploadedImageView)
        
        // Initialize UI elements
        statusText = findViewById(R.id.statusText)
        fpsText = findViewById(R.id.fpsText)
        flashButton = findViewById(R.id.flashButton)
        cameraSwitchButton = findViewById(R.id.cameraSwitchButton)
        settingsButton = findViewById(R.id.settingsButton)
        imageUploadButton = findViewById(R.id.imageUploadButton)
        
        // Set up button click listeners
        setupButtonListeners()
        
        // Initially enable flash button (back camera)
        flashButton.isEnabled = true
        flashButton.alpha = 1.0f

        textureView = findViewById(R.id.textureView)
        textureView.surfaceTextureListener = object:TextureView.SurfaceTextureListener{
            override fun onSurfaceTextureAvailable(p0: SurfaceTexture, p1: Int, p2: Int) {
                // Get the actual display size (full screen)
                val displayMetrics = resources.displayMetrics
                displaySize = Size(displayMetrics.widthPixels, displayMetrics.heightPixels)
                open_camera()
            }
            override fun onSurfaceTextureSizeChanged(p0: SurfaceTexture, p1: Int, p2: Int) {
                val displayMetrics = resources.displayMetrics
                displaySize = Size(displayMetrics.widthPixels, displayMetrics.heightPixels)
            }

            override fun onSurfaceTextureDestroyed(p0: SurfaceTexture): Boolean {
                return false
            }

            override fun onSurfaceTextureUpdated(p0: SurfaceTexture) {
                // Only process camera frames when not showing uploaded image
                if (isShowingUploadedImage) return
                
                bitmap = textureView.bitmap!!
                var image = TensorImage.fromBitmap(bitmap)
                image = imageProcessor.process(image)

                val outputs = model.process(image)
                val locations = outputs.locationsAsTensorBuffer.floatArray
                val classes = outputs.classesAsTensorBuffer.floatArray
                val scores = outputs.scoresAsTensorBuffer.floatArray
                val numberOfDetections = outputs.numberOfDetectionsAsTensorBuffer.floatArray

                var mutable = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                val canvas = Canvas(mutable)

                val h = mutable.height
                val w = mutable.width
                paint.textSize = h/15f
                paint.strokeWidth = h/85f
                
                // Track detections and update UI
                val detectedObjects = mutableListOf<String>()
                var x = 0
                scores.forEachIndexed { index, fl ->
                    x = index
                    x *= 4
                    if(fl > 0.5){
                        val className = labels.get(classes.get(index).toInt())
                        val confidence = (fl * 100).toInt()
                        detectedObjects.add("$className ($confidence%)")
                        
                        paint.setColor(colors.get(index))
                        paint.style = Paint.Style.STROKE
                        canvas.drawRect(RectF(locations.get(x+1)*w, locations.get(x)*h, locations.get(x+3)*w, locations.get(x+2)*h), paint)
                        paint.style = Paint.Style.FILL
                        canvas.drawText("$className $confidence%", locations.get(x+1)*w, locations.get(x)*h, paint)
                    }
                }

                // Update status indicator based on detections
                updateStatusIndicator(detectedObjects.isNotEmpty())
                
                // Update FPS
                updateFPS()
                
                imageView.setImageBitmap(mutable)
            }
        }

        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager

    }

    override fun onDestroy() {
        super.onDestroy()
        model.close()
    }
    
    override fun onResume() {
        super.onResume()
        enableFullScreen()
    }
    
    override fun onPause() {
        super.onPause()
        exitFullScreen()
    }
    
    private fun enableFullScreen() {
        // Hide the status bar and navigation bar
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val insetsController = WindowInsetsControllerCompat(window, window.decorView)
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        
        // Keep screen on
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    
    private fun exitFullScreen() {
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val insetsController = WindowInsetsControllerCompat(window, window.decorView)
        insetsController.show(WindowInsetsCompat.Type.systemBars())
        
        // Remove keep screen on flag
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    @SuppressLint("MissingPermission")
    fun open_camera(){
        // Find the appropriate camera ID
        val cameraId = findCameraId()
        val characteristics = cameraManager.getCameraCharacteristics(cameraId)
        val map = characteristics.get(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val sizes = map?.getOutputSizes(SurfaceTexture::class.java)
        
        // Choose the largest preview size for better quality
        previewSize = chooseOptimalSize(sizes)
        
        // Set the aspect ratio on the custom TextureView
        previewSize?.let { size ->
            runOnUiThread {
                (textureView as AspectRatioTextureView).setAspectRatio(size.width, size.height)
                textureView.requestLayout()
            }
        }
        
        cameraManager.openCamera(cameraId, object:CameraDevice.StateCallback(){
            override fun onOpened(p0: CameraDevice) {
                cameraDevice = p0

                var surfaceTexture = textureView.surfaceTexture
                surfaceTexture?.setDefaultBufferSize(previewSize?.width ?: 1920, previewSize?.height ?: 1080)
                var surface = Surface(surfaceTexture)

                captureRequestBuilder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                captureRequestBuilder?.addTarget(surface)
                
                // Don't set flash mode here - wait for session to be configured

                cameraDevice.createCaptureSession(listOf(surface), object: CameraCaptureSession.StateCallback(){
                    override fun onConfigured(p0: CameraCaptureSession) {
                        captureSession = p0
                        
                        // Set flash mode after session is configured
                        updateFlashMode()
                        
                        captureRequestBuilder?.let { builder ->
                            p0.setRepeatingRequest(builder.build(), null, null)
                        }
                    }
                    override fun onConfigureFailed(p0: CameraCaptureSession) {
                    }
                }, handler)
            }

            override fun onDisconnected(p0: CameraDevice) {

            }

            override fun onError(p0: CameraDevice, p1: Int) {

            }
        }, handler)
    }

    fun get_permission(){
        if(ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED){
            requestPermissions(arrayOf(android.Manifest.permission.CAMERA), 101)
        }
    }
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if(grantResults[0] != PackageManager.PERMISSION_GRANTED){
            get_permission()
        }
    }
    
    private fun chooseOptimalSize(choices: Array<Size>?): Size? {
        if (choices == null) return null
        
        // Choose the largest available size for better quality
        // This will be scaled down by the AspectRatioTextureView to maintain aspect ratio
        return choices.maxByOrNull { it.width * it.height }
    }
    
    private fun setupButtonListeners() {
        flashButton.setOnClickListener {
            toggleFlash()
        }
        
        cameraSwitchButton.setOnClickListener {
            switchCamera()
        }
        
        settingsButton.setOnClickListener {
            showSettings()
        }
        
        imageUploadButton.setOnClickListener {
            openImagePicker()
        }
    }
    
    private fun updateStatusIndicator(hasDetections: Boolean) {
        runOnUiThread {
            if (hasDetections) {
                statusText.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_light))
            } else {
                statusText.setTextColor(ContextCompat.getColor(this, android.R.color.holo_red_light))
            }
        }
    }
    
    private fun updateFPS() {
        frameCount++
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastFpsTime >= 1000) {
            currentFps = frameCount
            frameCount = 0
            lastFpsTime = currentTime
            
            runOnUiThread {
                fpsText.text = "$currentFps FPS"
            }
        }
    }
    
    private fun toggleFlash() {
        isFlashOn = !isFlashOn
        updateFlashMode()
        
        runOnUiThread {
            flashButton.setImageResource(
                if (isFlashOn) R.drawable.ic_flash_on else R.drawable.ic_flash_off
            )
        }
        
    }
    
    private fun updateFlashMode() {
        try {
            captureRequestBuilder?.let { builder ->
                if (isFlashOn) {
                    builder.set(android.hardware.camera2.CaptureRequest.FLASH_MODE, 
                        android.hardware.camera2.CaptureRequest.FLASH_MODE_TORCH)
                } else {
                    builder.set(android.hardware.camera2.CaptureRequest.FLASH_MODE, 
                        android.hardware.camera2.CaptureRequest.FLASH_MODE_OFF)
                }
                
                // Update the capture session with new flash setting
                captureSession?.let { session ->
                    try {
                        session.setRepeatingRequest(builder.build(), null, null)
                    } catch (e: Exception) {
                        // Session might be closed, ignore
                    }
                }
            }
        } catch (e: Exception) {
            // Handle any flash-related errors gracefully
        }
    }
    
    private fun switchCamera() {
        try {
            // Close current camera and reset state
            captureSession?.close()
            cameraDevice.close()
            
            // Switch camera ID
            currentCameraId = if (currentCameraId == "0") "1" else "0"
            
            // Reset flash state for front camera (front cameras usually don't have flash)
            if (currentCameraId == "1") {
                isFlashOn = false
                runOnUiThread {
                    flashButton.setImageResource(R.drawable.ic_flash_off)
                    flashButton.isEnabled = false
                    flashButton.alpha = 0.5f
                }
            } else {
                runOnUiThread {
                    flashButton.isEnabled = true
                    flashButton.alpha = 1.0f
                }
            }
            
            // Update button text
            runOnUiThread {
                val parentLayout = cameraSwitchButton.parent as LinearLayout
                val textView = parentLayout.getChildAt(1) as TextView
                textView.text = if (currentCameraId == "1") "Back" else "Front"
            }
            
            // Wait a moment for camera to close, then reopen
            handler.postDelayed({
                try {
                    open_camera()
                } catch (e: Exception) {
                    // Handle camera opening errors
                    runOnUiThread {
                        // Handle camera opening errors silently
                    }
                }
            }, 200) // Increased delay for better stability
            
        } catch (e: Exception) {
            // Handle switching errors gracefully
            runOnUiThread {
                // Handle switching errors silently
            }
        }
    }
    
    private fun showSettings() {
        android.app.AlertDialog.Builder(this)
            .setTitle("🔍 Realtime-object detection app")
            .setMessage("""
                🚀 **Real-time Object Detection App**
                
                **AI Models:**
                📱 Live Camera: SSD MobileNet v1 (TensorFlow Lite)
                🖼️ Image Upload: YOLOv5s (TensorFlow Lite)
                
                **Features:**
                ✅ Real-time object detection
                ✅ Live camera preview with FPS counter
                ✅ Image upload and analysis
                ✅ Front/back camera switching
                ✅ Flash control
                ✅ Detection confidence indicators
                
                **Controls:**
                🔦 Flash: Toggle camera flash
                📷 Front: Switch between cameras
                📤 Upload: Select image for analysis
                ℹ️ Info: Show this information
                
                **Detection Classes:** 80 COCO objects
                **Performance:** Optimized for mobile devices
                
                Version: 1.0 | Framework: TensorFlow Lite
            """.trimIndent())
            .setPositiveButton("Got it!", null)
            .setNeutralButton("About", null)
            .show()
    }
    
    private fun findCameraId(): String {
        val cameraIds = cameraManager.cameraIdList
        return when {
            currentCameraId == "1" && cameraIds.contains("1") -> "1" // Front camera
            cameraIds.contains("0") -> "0" // Back camera
            cameraIds.isNotEmpty() -> cameraIds[0] // Fallback to first available
            else -> "0" // Default
        }
    }
    
    private fun openImagePicker() {
        imagePickerLauncher.launch("image/*")
    }
    
    private fun processSelectedImage(imageUri: android.net.Uri) {
        try {
            val inputStream = contentResolver.openInputStream(imageUri)
            val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            
            if (bitmap != null) {
                // Process the image with YOLOv5 detector
                val detections = yolov5Detector.detect(bitmap)
                
                // Create a mutable bitmap for drawing
                val mutableBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                val canvas = Canvas(mutableBitmap)
                
                // Draw detection results
                drawYoloDetections(canvas, detections, bitmap.width, bitmap.height)
                
                // Display the result
                runOnUiThread {
                    // Mark that we're showing uploaded image
                    isShowingUploadedImage = true
                    
                    // Set the aspect ratio for the uploaded image
                    uploadedImageView.setAspectRatio(bitmap.width, bitmap.height)
                    
                    // Show the processed image in the separate overlay
                    uploadedImageView.setImageBitmap(mutableBitmap)
                    uploadedImageView.visibility = android.view.View.VISIBLE
                    
                    updateStatusIndicatorFromYolo(detections.isNotEmpty())
                    
                    // Add a "Back to Camera" button functionality
                    uploadedImageView.setOnClickListener {
                        returnToCameraView()
                    }
                    
                    // Show instruction toast
                    android.widget.Toast.makeText(this, "👆 Tap image to return to camera", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        } catch (e: Exception) {
            // Handle error silently
        }
    }
    
    private fun drawYoloDetections(canvas: Canvas, detections: ArrayList<Recognition>, imageWidth: Int, imageHeight: Int) {
        val paint = Paint()
        paint.textSize = imageHeight / 20f
        paint.strokeWidth = imageHeight / 200f
        
        detections.forEachIndexed { index, detection ->
            val color = colors[index % colors.size]
            paint.color = color
            
            // Draw bounding box
            paint.style = Paint.Style.STROKE
            canvas.drawRect(detection.location, paint)
            
            // Draw label and confidence
            paint.style = Paint.Style.FILL
            val label = "${detection.labelName} ${(detection.confidence * 100).toInt()}%"
            canvas.drawText(label, detection.location.left, detection.location.top - 10, paint)
        }
    }
    
    private fun updateStatusIndicatorFromYolo(hasDetections: Boolean) {
        if (hasDetections) {
            statusText.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_light))
        } else {
            statusText.setTextColor(ContextCompat.getColor(this, android.R.color.holo_red_light))
        }
    }
    
    private fun returnToCameraView() {
        // Mark that we're returning to camera view
        isShowingUploadedImage = false
        
        // Hide the uploaded image overlay
        uploadedImageView.visibility = android.view.View.GONE
        uploadedImageView.setImageBitmap(null)
        uploadedImageView.setOnClickListener(null) // Remove click listener
        
        // Camera preview and detection overlay continue normally
        
        // Reset status indicator
        statusText.setTextColor(ContextCompat.getColor(this, android.R.color.holo_red_light))
    }
    
}