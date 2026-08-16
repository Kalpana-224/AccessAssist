package com.example.accessassist;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.util.Log;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.accessassist.databinding.ActivityObjectDetectionBinding;
import com.google.common.util.concurrent.ListenableFuture;
import com.objectdetection.yolov8tflite.Detector;
import com.objectdetection.yolov8tflite.BoundingBox;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Ensure these constants and classes exist in your project
import static com.objectdetection.yolov8tflite.Constants.LABELS_PATH;
import static com.objectdetection.yolov8tflite.Constants.MODEL_PATH;

public class ObjectDetection extends AppCompatActivity implements Detector.DetectorListener {

    private static final String TAG = "Camera";
    private static final int REQUEST_CODE_PERMISSIONS = 10;
    private static final String[] REQUIRED_PERMISSIONS = new String[]{Manifest.permission.CAMERA};

    private ActivityObjectDetectionBinding binding;
    private final boolean isFrontCamera = false;

    private Preview preview;
    private ImageAnalysis imageAnalyzer;
    private Camera camera;
    private ProcessCameraProvider cameraProvider;
    private Detector detector;

    private ExecutorService cameraExecutor;

    private TextToSpeech textToSpeech;
    private long lastSpeakTime = 0;
    private static final long SPEAK_INTERVAL_MS = 3000; // 3 seconds cooldown

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityObjectDetectionBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        cameraExecutor = Executors.newSingleThreadExecutor();

        cameraExecutor.execute(() -> {
            detector = new Detector(getBaseContext(), MODEL_PATH, LABELS_PATH, this);
        });

        // Initialize TextToSpeech
        textToSpeech = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech.setLanguage(Locale.US);
            } else {
                Log.e(TAG, "TextToSpeech initialization failed");
            }
        });

        if (allPermissionsGranted()) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS);
        }

        bindListeners();
    }

    private void bindListeners() {
        binding.isGpu.setOnCheckedChangeListener((buttonView, isChecked) -> {
            cameraExecutor.submit(() -> {
                if (detector != null) {
                    detector.restart(isChecked); 
                }
            });
            if (isChecked) {
                buttonView.setBackgroundColor(ContextCompat.getColor(getBaseContext(), R.color.orange));
            } else {
                buttonView.setBackgroundColor(ContextCompat.getColor(getBaseContext(), R.color.gray));
            }
        });
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases();
            } catch (ExecutionException | InterruptedException e) {
                // Handle any errors (including cancellation) here.
                Log.e(TAG, "Camera initialization failed.", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCameraUseCases() {
        if (cameraProvider == null) {
            throw new IllegalStateException("Camera initialization failed.");
        }

        int rotation = binding.viewFinder.getDisplay().getRotation();

        CameraSelector cameraSelector = new CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .build();

        ResolutionSelector resolutionSelector = new ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .build();

        preview = new Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(rotation)
                .build();

        imageAnalyzer = new ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setTargetRotation(binding.viewFinder.getDisplay().getRotation())
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build();

        imageAnalyzer.setAnalyzer(cameraExecutor, imageProxy -> {
            Bitmap bitmapBuffer = Bitmap.createBitmap(
                    imageProxy.getWidth(),
                    imageProxy.getHeight(),
                    Bitmap.Config.ARGB_8888
            );

            imageProxy.getPlanes()[0].getBuffer().rewind();
            bitmapBuffer.copyPixelsFromBuffer(imageProxy.getPlanes()[0].getBuffer());

            int imageRotation = imageProxy.getImageInfo().getRotationDegrees();
            imageProxy.close();

            Matrix matrix = new Matrix();
            matrix.postRotate(imageRotation);

            if (isFrontCamera) {
                matrix.postScale(
                        -1f,
                        1f,
                        imageProxy.getWidth(),
                        imageProxy.getHeight()
                );
            }

            Bitmap rotatedBitmap = Bitmap.createBitmap(
                    bitmapBuffer, 0, 0, bitmapBuffer.getWidth(), bitmapBuffer.getHeight(),
                    matrix, true
            );

            if (detector != null) {
                detector.detect(rotatedBitmap);
            }
        });

        cameraProvider.unbindAll();

        try {
            camera = cameraProvider.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview,
                    imageAnalyzer
            );

            preview.setSurfaceProvider(binding.viewFinder.getSurfaceProvider());
        } catch (Exception exc) {
            Log.e(TAG, "Use case binding failed", exc);
        }
    }

    private boolean allPermissionsGranted() {
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(getBaseContext(), permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private final ActivityResultLauncher<String[]> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean cameraPermission = result.get(Manifest.permission.CAMERA);
                if (cameraPermission != null && cameraPermission) {
                    startCamera();
                }
            });

    @Override
    protected void onResume() {
        super.onResume();
        if (allPermissionsGranted()) {
            startCamera();
        } else {
            requestPermissionLauncher.launch(REQUIRED_PERMISSIONS);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (detector != null) {
            detector.close();
        }
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
        }
        cameraExecutor.shutdown();
    }

    @Override
    public void onEmptyDetect() {
        runOnUiThread(() -> binding.overlay.clear());
    }

    @Override
    public void onDetect(@NonNull List<BoundingBox> boundingBoxes, long inferenceTime) {
        runOnUiThread(() -> {
            binding.inferenceTime.setText(inferenceTime + "ms");
            binding.overlay.setResults(boundingBoxes);
            binding.overlay.invalidate();

            long currentTime = System.currentTimeMillis();
            if (currentTime - lastSpeakTime > SPEAK_INTERVAL_MS && !boundingBoxes.isEmpty()) {
                Set<String> uniqueLabels = new HashSet<>();
                for (BoundingBox box : boundingBoxes) {
                    uniqueLabels.add(box.getClsName());
                }

                if (!uniqueLabels.isEmpty()) {
                    StringBuilder speechText = new StringBuilder();
                    for (String label : uniqueLabels) {
                        speechText.append(label).append(", ");
                    }
                    textToSpeech.speak(speechText.toString(), TextToSpeech.QUEUE_FLUSH, null, null);
                    lastSpeakTime = currentTime;
                }
            }
        });
    }
}
