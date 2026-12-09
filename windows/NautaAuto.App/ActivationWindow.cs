using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using NautaAuto.Core;

namespace NautaAuto.App;

/// <summary>Ventana de activación: la app no abre sin la clave correcta.</summary>
public class ActivationWindow : Window
{
    public string Code { get; private set; } = "";

    public ActivationWindow()
    {
        var deviceId = DeviceInfo.DeviceId();
        Title = "Activar NautaAuto";
        Width = 380;
        SizeToContent = SizeToContent.Height;
        ResizeMode = ResizeMode.NoResize;
        WindowStartupLocation = WindowStartupLocation.CenterScreen;
        Background = (Brush)FindResource("WindowBg");
        Foreground = (Brush)FindResource("TextMain");
        FontFamily = new FontFamily("Segoe UI");

        var logo = new System.Windows.Controls.Image
        {
            Source = new System.Windows.Media.Imaging.BitmapImage(new System.Uri("pack://application:,,,/Assets/logo_mark.png")),
            Width = 120, Height = 120,
        };
        var title = new TextBlock { Text = "NautaAuto", FontSize = 28, FontWeight = FontWeights.Bold, HorizontalAlignment = HorizontalAlignment.Center };
        var sub = new TextBlock
        {
            Text = "ACTIVACIÓN", Foreground = (Brush)FindResource("Cyan"),
            HorizontalAlignment = HorizontalAlignment.Center, Margin = new Thickness(0, 2, 0, 16),
        };
        var info = new TextBlock
        {
            Text = "Envíe este ID de equipo a JCell para recibir su código de activación.", TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center, Foreground = (Brush)FindResource("TextDim"),
        };
        var idText = new TextBlock
        {
            Text = deviceId, FontSize = 22, FontWeight = FontWeights.SemiBold, Foreground = (Brush)FindResource("Cyan"),
            HorizontalAlignment = HorizontalAlignment.Center, Margin = new Thickness(0, 12, 0, 0),
        };
        var copy = new Button { Content = "Copiar ID", Margin = new Thickness(0, 6, 0, 0), HorizontalAlignment = HorizontalAlignment.Center, Padding = new Thickness(12, 4, 12, 4) };
        copy.Click += (_, _) => { try { Clipboard.SetText(deviceId); } catch { } };
        var box = new TextBox { Margin = new Thickness(0, 12, 0, 6), Padding = new Thickness(10), MaxLength = 32, FontSize = 16 };
        var error = new TextBlock { Text = "Código incorrecto para este equipo", Foreground = new SolidColorBrush(Color.FromRgb(0xFF, 0x53, 0x70)), Visibility = Visibility.Hidden };
        var ok = new Button { Content = "Activar", Height = 48, Margin = new Thickness(0, 10, 0, 0), IsDefault = true, Style = (Style)FindResource("GradientButton") };
        var credits = new TextBlock
        {
            Text = "Desarrollada y distribuida por JCell Taller de Telefonía Móvil.\nCreador: Adiel Chirolde García.",
            TextAlignment = TextAlignment.Center, FontSize = 11, Foreground = (Brush)FindResource("TextDim"), Margin = new Thickness(0, 20, 0, 0),
        };

        var panel = new StackPanel { Margin = new Thickness(28) };
        panel.Children.Add(logo);
        panel.Children.Add(title);
        panel.Children.Add(sub);
        panel.Children.Add(info);
        panel.Children.Add(idText);
        panel.Children.Add(copy);
        panel.Children.Add(box);
        panel.Children.Add(error);
        panel.Children.Add(ok);
        panel.Children.Add(credits);
        Content = panel;

        ok.Click += (_, _) =>
        {
            if (Activation.IsValid(box.Text, deviceId)) { Code = box.Text.Trim(); DialogResult = true; }
            else { error.Visibility = Visibility.Visible; Fx.Shake(box); }
        };
        box.TextChanged += (_, _) => error.Visibility = Visibility.Hidden;
        Loaded += (_, _) => { box.Focus(); Fx.StaggerIn(panel); };
    }
}
