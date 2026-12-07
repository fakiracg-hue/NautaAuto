using System;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Animation;

namespace NautaAuto.App;

/// <summary>Animaciones pequeñas compartidas por las ventanas.</summary>
public static class Fx
{
    /// <summary>Los hijos del panel aparecen uno tras otro (fundido + subida suave).</summary>
    public static void StaggerIn(System.Windows.Controls.Panel panel)
    {
        for (var i = 0; i < panel.Children.Count; i++)
        {
            var child = panel.Children[i];
            var move = new TranslateTransform(0, 30);
            child.RenderTransform = move;
            child.Opacity = 0;
            var delay = TimeSpan.FromMilliseconds(70 * i);
            var ease = new CubicEase { EasingMode = EasingMode.EaseOut };
            child.BeginAnimation(UIElement.OpacityProperty,
                new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(450)) { BeginTime = delay });
            move.BeginAnimation(TranslateTransform.YProperty,
                new DoubleAnimation(30, 0, TimeSpan.FromMilliseconds(450)) { BeginTime = delay, EasingFunction = ease });
        }
    }

    /// <summary>Sacudida horizontal para señalar un error.</summary>
    public static void Shake(UIElement element)
    {
        var move = new TranslateTransform();
        element.RenderTransform = move;
        var anim = new DoubleAnimationUsingKeyFrames { Duration = TimeSpan.FromMilliseconds(450) };
        double[] xs = { -14, 14, -10, 10, -5, 5, 0 };
        for (var i = 0; i < xs.Length; i++)
            anim.KeyFrames.Add(new LinearDoubleKeyFrame(xs[i], KeyTime.FromPercent((i + 1) / (double)xs.Length)));
        move.BeginAnimation(TranslateTransform.XProperty, anim);
    }
}
