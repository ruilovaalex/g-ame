package com.axel.controlmovil;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.widget.TextView;

/** Pone los iconos (res/drawable-nodpi) a la izquierda de un botón o título. */
final class Icons {
    static void put(TextView view, String name, int sizeDp) {
        Context context = view.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        int id = context.getResources().getIdentifier("ic_" + name, "drawable", context.getPackageName());
        if (id == 0) return;
        // Un halo claro detrás para que el icono oscuro se vea en los temas oscuros.
        GradientDrawable halo = new GradientDrawable();
        halo.setShape(GradientDrawable.OVAL);
        halo.setColor(0x55ffffff);
        LayerDrawable icon = new LayerDrawable(new Drawable[]{halo, context.getDrawable(id)});
        int inset = Math.round(2 * density);
        icon.setLayerInset(1, inset, inset, inset, inset);
        int size = Math.round(sizeDp * density);
        icon.setBounds(0, 0, size, size);
        view.setCompoundDrawables(icon, null, null, null);
        view.setCompoundDrawablePadding(Math.round(8 * density));
    }
}