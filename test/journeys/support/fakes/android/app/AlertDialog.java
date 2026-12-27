package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import fake.Device;

/**
 * A dialog on the fake phone. Its three buttons are real Buttons: a tap runs the builder's listener and dismisses the
 * dialog, unless the app set its own click listener on the button. Items dismiss the dialog when tapped.
 */
public class AlertDialog implements DialogInterface {
    public static final int BUTTON_POSITIVE = -1, BUTTON_NEGATIVE = -2, BUTTON_NEUTRAL = -3;
    final Context context; CharSequence title, message; View view; CharSequence[] items; OnClickListener itemListener;
    OnCancelListener cancel; OnDismissListener dismiss; boolean showing;
    final Button positive, negative, neutral;
    private final Window window = new Window();
    AlertDialog(Builder b) {
        context = b.context; title = b.title; message = b.message; view = b.view; items = b.items; itemListener = b.itemListener; cancel = b.cancel;
        positive = button(b.positiveText, b.positive, BUTTON_POSITIVE);
        negative = button(b.negativeText, b.negative, BUTTON_NEGATIVE);
        neutral = button(b.neutralText, b.neutral, BUTTON_NEUTRAL);
    }
    private Button button(CharSequence text, OnClickListener l, int which) {
        if (text == null) return null;
        Button button = new Button(context);
        button.setText(text);
        button.setOnClickListener(v -> { if (l != null) l.onClick(this, which); dismiss(); });
        return button;
    }
    public Button getButton(int which) { return which == BUTTON_POSITIVE ? positive : which == BUTTON_NEGATIVE ? negative : neutral; }
    public void setMessage(CharSequence m) { message = m; }
    public void setTitle(CharSequence t) { title = t; }
    public void setOnDismissListener(OnDismissListener l) { dismiss = l; }
    public void setOnCancelListener(OnCancelListener l) { cancel = l; }
    public Window getWindow() { return window; }
    public Context getContext() { return context; }
    public void show() { if (showing) return; showing = true; Device.now.dialogs.add(this); }
    public boolean isShowing() { return showing; }
    public void dismiss() {
        if (!showing) return;
        showing = false;
        Device.now.dialogs.remove(this);
        if (dismiss != null) dismiss.onDismiss(this);
    }
    public void cancel() { if (!showing) return; if (cancel != null) cancel.onCancel(this); dismiss(); }

    // What a step reads and taps.
    public CharSequence title() { return title; }
    public CharSequence message() { return message; }
    public View view() { return view; }
    public CharSequence[] items() { return items; }
    public void tapItem(int i) { OnClickListener l = itemListener; dismiss(); if (l != null) l.onClick(this, i); }

    public static class Builder {
        final Context context; CharSequence title, message, positiveText, negativeText, neutralText; View view; CharSequence[] items;
        OnClickListener positive, negative, neutral, itemListener; OnCancelListener cancel;
        public Builder(Context c) { context = c; }
        public Context getContext() { return context; }
        public Builder setTitle(CharSequence t) { title = t; return this; }
        public Builder setMessage(CharSequence m) { message = m; return this; }
        public Builder setView(View v) { view = v; return this; }
        public Builder setItems(CharSequence[] i, OnClickListener l) { items = i; itemListener = l; return this; }
        public Builder setPositiveButton(CharSequence t, OnClickListener l) { positiveText = t; positive = l; return this; }
        public Builder setNegativeButton(CharSequence t, OnClickListener l) { negativeText = t; negative = l; return this; }
        public Builder setNeutralButton(CharSequence t, OnClickListener l) { neutralText = t; neutral = l; return this; }
        public Builder setOnCancelListener(OnCancelListener l) { cancel = l; return this; }
        public AlertDialog create() { return new AlertDialog(this); }
        public AlertDialog show() { AlertDialog d = create(); d.show(); return d; }
    }
}
