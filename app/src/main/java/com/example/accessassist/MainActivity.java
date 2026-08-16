package com.example.accessassist;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {
    Button btntts, btnstt, btnsrassist, btnObjd;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Text to Speech Botton
        btntts = (Button) findViewById(R.id.btntts);
        btntts.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, TexttoSpeech.class);
                startActivity(intent);
            }
        });

        // Speech to Text Botton
        btnstt = (Button) findViewById(R.id.btnstt);
        btnstt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, SpeechtoText.class);
                startActivity(intent);
            }
        });

        // Smart Reading Assistant Botton
        btnsrassist = (Button) findViewById(R.id.btnsrassist);
        btnsrassist.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, SmartReadingAssistant.class);
                startActivity(intent);
            }
        });

        // Object Detection Botton
        btnObjd = (Button) findViewById(R.id.btnObjd);
        btnObjd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, ObjectDetection.class);
                startActivity(intent);
            }
        });


    }
}