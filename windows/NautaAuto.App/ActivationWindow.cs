using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using NautaAuto.Core;

namespace NautaAuto.App;

/// <summary>Ventana de activación: la app no abre sin la clave correcta.</summary>
public class ActivationWindow : Window
{
    public ActivationWindow()
    {
        Title = "Activar NautaAuto";
        Width = 360;
        SizeToContent = SizeToContent.Height;
        ResizeMode = ResizeMode.NoResize;
        WindowStartupLocation = WindowStartupLocation.CenterScreen;

        var box = new TextBox { Margin = new Thickness(0, 12, 0, 8), Padding = new Thickness(6), MaxLength = 32 };
        var error = new TextBlock { Text = "Clave incorrecta", Foreground = Brushes.Firebrick, Visibility = Visibility.Collapsed };
        var ok = new Button { Content = "Activar", Height = 36, Margin = new Thickness(0, 8, 0, 0), IsDefault = true };
        ok.Click += (_, _) =>
        {
            if (Activation.IsValid(box.Text)) DialogResult = true;
            else error.Visibility = Visibility.Visible;
        };

        var panel = new StackPanel { Margin = new Thickness(20) };
        panel.Children.Add(new TextBlock { Text = "Introduzca la clave de activación", FontSize = 16 });
        panel.Children.Add(box);
        panel.Children.Add(error);
        panel.Children.Add(ok);
        Content = panel;
        Loaded += (_, _) => box.Focus();
    }
}
