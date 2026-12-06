package com.cinimixi.addadi;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

/** بيطلع لمّا تحط الويدجت: بتكتب اسم الشانل */
public class WidgetConfigActivity extends Activity {

    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setResult(RESULT_CANCELED);
        setContentView(R.layout.config);

        Bundle ex = getIntent().getExtras();
        if (ex != null) widgetId = ex.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }

        final EditText input = findViewById(R.id.c_input);
        final Button btn = findViewById(R.id.c_btn);
        final TextView status = findViewById(R.id.c_status);

        String old = Store.query(this, widgetId);
        if (old != null) input.setText(old);

        View.OnClickListener go = v -> {
            final String q = input.getText().toString().trim();
            if (q.isEmpty()) { status.setText("اكتب اسم الشانل"); return; }
            btn.setEnabled(false);
            status.setText("عم فتّش...");
            new Thread(() -> {
                try {
                    Yt.Channel ch = Yt.fetch(this, q);
                    Store.setQuery(this, widgetId, q);
                    Store.save(this, widgetId, ch);
                    Yt.saveAvatar(this, ch);
                    runOnUiThread(() -> done());
                } catch (Yt.YtException e) {
                    runOnUiThread(() -> { status.setText(e.getMessage()); btn.setEnabled(true); });
                } catch (Exception e) {
                    runOnUiThread(() -> { status.setText("ما زبط، تأكّد من النت وجرّب مرّة تانية"); btn.setEnabled(true); });
                }
            }).start();
        };
        btn.setOnClickListener(go);
        input.setOnEditorActionListener((tv, action, ev) -> {
            if (action == EditorInfo.IME_ACTION_DONE) { go.onClick(btn); return true; }
            return false;
        });
    }

    private void done() {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        SubWidget.render(this, mgr, widgetId, false);
        SubWidget.schedulePeriodic(this);
        Intent res = new Intent();
        res.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        setResult(RESULT_OK, res);
        finish();
    }
}
