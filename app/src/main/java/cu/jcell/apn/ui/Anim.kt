package cu.jcell.apn.ui

import android.animation.ObjectAnimator
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView

/** Animaciones pequeñas compartidas por las pantallas. */
object Anim {
    /** Los hijos entran uno tras otro (fundido + subida suave). */
    fun staggerIn(group: ViewGroup) {
        for (i in 0 until group.childCount) {
            val v = group.getChildAt(i)
            v.alpha = 0f
            v.translationY = 40f
            v.animate().alpha(1f).translationY(0f)
                .setStartDelay(70L * i).setDuration(450).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    /** Sacudida horizontal para indicar error. */
    fun shake(view: View) {
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -24f, 24f, -16f, 16f, -8f, 8f, 0f)
            .setDuration(450).start()
    }

    /** Cambia el texto con un fundido corto; no hace nada si es el mismo. */
    fun fadeText(tv: TextView, text: CharSequence) {
        if (tv.text.toString() == text.toString()) return
        tv.animate().setStartDelay(0).alpha(0f).setDuration(120).withEndAction {
            tv.text = text
            tv.animate().setStartDelay(0).alpha(1f).setDuration(180).start()
        }.start()
    }
}
