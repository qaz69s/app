package com.tianse.jumprope.ui

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.tianse.jumprope.PoseJump
import java.util.concurrent.Executors

/** 摄像头预览 + 姿态识别计数 */
@Suppress("DEPRECATION")
@Composable
fun CameraView(
    front: Boolean,
    pose: PoseJump,
    onJump: () -> Unit,
    onVisible: (Boolean) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember {
        PreviewView(ctx).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(front, owner) {
        val main = ContextCompat.getMainExecutor(ctx)
        val exec = Executors.newSingleThreadExecutor()
        val detector = PoseDetection.getClient(
            PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()
        )
        val future = ProcessCameraProvider.getInstance(ctx)
        var provider: ProcessCameraProvider? = null
        var alive = true
        future.addListener({
            if (!alive) return@addListener
            try {
                val p = future.get(); provider = p
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(480, 640))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(exec) { proxy ->
                    val img = proxy.image
                    if (img == null || !alive) { proxy.close(); return@setAnalyzer }
                    val t = proxy.imageInfo.timestamp / 1_000_000
                    detector.process(InputImage.fromMediaImage(img, proxy.imageInfo.rotationDegrees))
                        .addOnSuccessListener(main) { r ->
                            if (!alive) return@addOnSuccessListener
                            val hit = pose.feed(r, t)
                            onVisible(pose.visible)
                            if (hit) onJump()
                        }
                        .addOnCompleteListener(main) { proxy.close() }
                }
                val sel = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                p.unbindAll()
                p.bindToLifecycle(owner, sel, preview, analysis)
            } catch (e: Exception) {
                onError("摄像头打开失败：${e.message}")
            }
        }, main)
        onDispose {
            alive = false
            provider?.unbindAll()
            detector.close()
            exec.shutdown()
        }
    }

    AndroidView(factory = { view }, modifier = modifier)
}
