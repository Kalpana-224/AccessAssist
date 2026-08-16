package com.example.accessassist;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.objectdetection.yolov8tflite.BoundingBox;

import java.util.LinkedList;
import java.util.List;

public class OverlayView extends View {
    private final List<Box> boxes = new LinkedList<>();
    private final Paint paintBox = new Paint();
    private final Paint paintText = new Paint();
    private Rect bounds = new Rect();

    public OverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paintBox.setColor(Color.RED);
        paintBox.setStyle(Paint.Style.STROKE);
        paintBox.setStrokeWidth(8.0f);

        paintText.setColor(Color.RED);
        paintText.setTextSize(64.0f);
        paintText.setStyle(Paint.Style.FILL);
    }

    public void setResults(List<BoundingBox> boundingBoxes) {
        this.boxes.clear();

        for (BoundingBox bbox : boundingBoxes) {
            float left = bbox.getX1() * getWidth();
            float top = bbox.getY1() * getHeight();
            float right = bbox.getX2() * getWidth();
            float bottom = bbox.getY2() * getHeight();

            RectF rect = new RectF(left, top, right, bottom);
            String label = bbox.getClsName();

            this.boxes.add(new Box(rect, label));
        }

        invalidate();
    }


    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (Box box : boxes) {
            canvas.drawRect(box.rect, paintBox);
            
            // Draw text background for better visibility
            paintText.getTextBounds(box.label, 0, box.label.length(), bounds);
            Paint backgroundPaint = new Paint();
            backgroundPaint.setColor(Color.WHITE);
            backgroundPaint.setStyle(Paint.Style.FILL);
            
            canvas.drawRect(
                box.rect.left, 
                box.rect.top - bounds.height() - 10, 
                box.rect.left + bounds.width(), 
                box.rect.top, 
                backgroundPaint
            );
            
            canvas.drawText(box.label, box.rect.left, box.rect.top - 5, paintText);
        }
    }

    public static class Box {
        RectF rect;
        String label;

        public Box(RectF rect, String label) {
            this.rect = rect;
            this.label = label;
        }
    }

    public void clear() {
        this.boxes.clear();
        invalidate();
    }
}
