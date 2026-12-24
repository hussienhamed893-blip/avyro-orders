package com.avyro.orders2;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The crash report, written with framework pieces only so it cannot fail the way the app did. */
public class CrashActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String text = getIntent() == null ? null : getIntent().getStringExtra("text");
        if (text == null) {
            text = Crash.pending(this);
        }
        if (text == null) {
            text = "مفيش تفاصيل محفوظة.";
        }
        final String shown = text;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(0xFF0B0D12);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("حصل خطأ والتطبيق قفل — صوّر الشاشة دي");
        title.setTextSize(18f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(0xFFF87171);
        title.setGravity(Gravity.RIGHT);
        root.addView(title);

        TextView body = new TextView(this);
        body.setText(shown);
        body.setTextSize(12f);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextColor(0xFFF2F4F7);
        body.setTextIsSelectable(true);
        body.setGravity(Gravity.LEFT);
        body.setTextDirection(View.TEXT_DIRECTION_LTR);
        body.setPadding(0, pad, 0, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button copy = new Button(this);
        copy.setText("انسخ التفاصيل");
        copy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ClipboardManager manager = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    manager.setPrimaryClip(ClipData.newPlainText("crash", shown));
                } catch (Throwable ignored) {
                    // Nothing to do if the clipboard is unavailable.
                }
            }
        });
        root.addView(copy);

        Button close = new Button(this);
        close.setText("إغلاق");
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Crash.clear(CrashActivity.this);
                finish();
            }
        });
        root.addView(close);

        setContentView(root);
    }
}
