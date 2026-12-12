package com.feinanshu.duiyucompiler;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.Layout;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.EditText;

public class CodeEditor extends EditText {

    private static final int C_GUTTER_BG = 0xFFE8F5FC;
    private static final int C_GUTTER_LINE = 0xFFA4C1D7;
    private static final int C_GUTTER_TXT = 0xFF3A526C;

    private final Paint numPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gutterPaint = new Paint();
    private final Paint linePaint = new Paint();

    private int gutterWidth;

    public CodeEditor(Context c) {
        super(c);
        setTypeface(Typeface.MONOSPACE);
        setTextSize(13);
        setTextColor(0xFF122337);
        setBackgroundColor(0xFFFFFFFF);
        setGravity(Gravity.TOP | Gravity.START);
        setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        setHorizontallyScrolling(false);
        setOverScrollMode(OVER_SCROLL_NEVER);

        numPaint.setTypeface(Typeface.MONOSPACE);
        numPaint.setTextSize(sp(10));
        numPaint.setTextAlign(Paint.Align.RIGHT);

        gutterPaint.setColor(C_GUTTER_BG);
        linePaint.setColor(C_GUTTER_LINE);

        addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                refreshGutter();
            }
        });
        refreshGutter();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private float sp(int v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    private void refreshGutter() {
        int logical = 1;
        CharSequence t = getText();
        for (int i = 0; i < t.length(); i++) {
            if (t.charAt(i) == '\n') {
                logical++;
            }
        }
        int digits = String.valueOf(logical).length();
        if (digits < 2) {
            digits = 2;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits; i++) {
            sb.append('0');
        }
        int want = (int) numPaint.measureText(sb.toString()) + dp(16);
        if (want != gutterWidth) {
            gutterWidth = want;
            setPadding(gutterWidth, dp(10), dp(8), dp(10));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Layout l = getLayout();
        if (l == null) {
            super.onDraw(canvas);
            return;
        }

        canvas.drawRect(0, 0, gutterWidth, getHeight(), gutterPaint);
        canvas.drawRect(gutterWidth - dp(1), 0, gutterWidth, getHeight(), linePaint);

        int base = getExtendedPaddingTop();
        int lines = l.getLineCount();
        int logical = 1;
        for (int i = 0; i < lines; i++) {
            int start = l.getLineStart(i);
            boolean head = start == 0 || getText().charAt(start - 1) == '\n';
            int top = base + l.getLineTop(i);
            int bottom = base + l.getLineBottom(i);
            if (head) {
                if (bottom > 0 && top < getHeight()) {
                    int h = l.getLineBottom(i) - l.getLineTop(i);
                    float baseline = top + h / 2f - (numPaint.ascent() + numPaint.descent()) / 2f;
                    canvas.drawText(String.valueOf(logical), gutterWidth - dp(7), baseline, numPaint);
                }
                logical++;
            }
            if (top > getHeight()) {
                break;
            }
        }
        super.onDraw(canvas);
    }

    public int gotoOffset(int offset) {
        if (offset < 0) {
            return -1;
        }
        int pos = Math.min(offset, getText().length());
        setSelection(pos);
        Layout l = getLayout();
        if (l == null) {
            return -1;
        }
        return l.getLineForOffset(pos);
    }
}