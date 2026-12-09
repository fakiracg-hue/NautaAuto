using System;
using System.Linq;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using Generador.Core;

namespace Generador;

/// <summary>Generador de códigos de activación de JCell para Windows.</summary>
public class MainWindow : Window
{
    private readonly Store _store = Store.Load();
    private readonly ContentControl _host = new();

    public MainWindow()
    {
        Title = "JCell Generador";
        Width = 460;
        Height = 720;
        MinHeight = 520;
        WindowStartupLocation = WindowStartupLocation.CenterScreen;
        Background = (Brush)FindResource("WindowBg");
        Foreground = (Brush)FindResource("TextMain");
        FontFamily = new FontFamily("Segoe UI");
        Content = new ScrollViewer { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, Content = _host };
        ShowPanel(_store.Secret.Length == 0);
    }

    private Brush Res(string key) => (Brush)FindResource(key);

    private TextBlock Text(string text, double size = 13, string? brush = null, bool bold = false, TextAlignment align = TextAlignment.Left) => new()
    {
        Text = text, FontSize = size, FontWeight = bold ? FontWeights.Bold : FontWeights.Normal, TextWrapping = TextWrapping.Wrap,
        TextAlignment = align, Foreground = Res(brush ?? "TextMain"),
    };

    private StackPanel Header(string subtitle)
    {
        var panel = new StackPanel { Margin = new Thickness(28) };
        panel.Children.Add(new System.Windows.Controls.Image
        {
            Source = new System.Windows.Media.Imaging.BitmapImage(new Uri("pack://application:,,,/Assets/logo_mark.png")),
            Width = 90, Height = 90,
        });
        var title = Text("JCell Generador", 26, bold: true, align: TextAlignment.Center);
        var sub = Text(subtitle, 13, "Cyan", align: TextAlignment.Center);
        sub.Margin = new Thickness(0, 2, 0, 18);
        panel.Children.Add(title);
        panel.Children.Add(sub);
        return panel;
    }

    private void Credits(StackPanel panel)
    {
        var c = Text("Desarrollada y distribuida por JCell Taller de Telefonía Móvil.\nCreador: Adiel Chirolde García.", 11, "TextDim", align: TextAlignment.Center);
        c.Margin = new Thickness(0, 24, 0, 0);
        panel.Children.Add(c);
    }

    private void ShowPanel(bool askSecret)
    {
        var panel = askSecret ? SecretPanel() : GeneratorPanel();
        _host.Content = panel;
        Fx.StaggerIn(panel);
    }

    private StackPanel SecretPanel()
    {
        var panel = Header("CLAVE MAESTRA");
        var info = Text("Escriba la clave maestra (el mismo valor del secreto ACTIVATION_SECRET de GitHub). Se guarda cifrada en este equipo y no viaja dentro de la app.", 13, "TextDim", align: TextAlignment.Center);
        var box = new PasswordBox { Margin = new Thickness(0, 14, 0, 10), Padding = new Thickness(10), FontSize = 16 };
        var save = new Button { Content = "Guardar", Height = 48, Style = (Style)FindResource("GradientButton"), IsDefault = true };
        save.Click += (_, _) =>
        {
            if (box.Password.Trim().Length == 0) return;
            _store.Secret = box.Password.Trim();
            _store.Save();
            ShowPanel(false);
        };
        panel.Children.Add(info);
        panel.Children.Add(box);
        panel.Children.Add(save);
        if (_store.Secret.Length > 0)
        {
            var cancel = new Button { Content = "Cancelar", Height = 44, Margin = new Thickness(0, 8, 0, 0), Style = (Style)FindResource("OutlineButton") };
            cancel.Click += (_, _) => ShowPanel(false);
            panel.Children.Add(cancel);
        }
        Credits(panel);
        return panel;
    }

    private StackPanel GeneratorPanel()
    {
        var panel = Header("CÓDIGOS DE ACTIVACIÓN");

        var app = new ComboBox { ItemsSource = TargetApp.All, SelectedIndex = 0, Margin = new Thickness(0, 0, 0, 10), Padding = new Thickness(10) };
        var client = new TextBox { Padding = new Thickness(10), FontSize = 15 };
        var id = new TextBox { Padding = new Thickness(10), FontSize = 18, MaxLength = 12, CharacterCasing = CharacterCasing.Upper };
        var error = Text("Debe tener 8 caracteres (formato XXXX-XXXX)", 12);
        error.Foreground = new SolidColorBrush(Color.FromRgb(0xFF, 0x53, 0x70));
        error.Visibility = Visibility.Collapsed;
        var generate = new Button { Content = "Generar código", Height = 48, Margin = new Thickness(0, 12, 0, 0), Style = (Style)FindResource("GradientButton"), IsDefault = true, IsEnabled = false };

        var result = new StackPanel { Visibility = Visibility.Collapsed, Margin = new Thickness(0, 18, 0, 0) };
        var codeLabel = Text("", 12, "TextDim", align: TextAlignment.Center);
        var codeText = Text("", 30, "Cyan", bold: true, align: TextAlignment.Center);
        var copy = new Button { Content = "Copiar código", Height = 44, Margin = new Thickness(0, 8, 0, 0), Style = (Style)FindResource("OutlineButton") };
        result.Children.Add(codeLabel);
        result.Children.Add(codeText);
        result.Children.Add(copy);

        var history = new ListBox { Height = 160, Margin = new Thickness(0, 6, 0, 0), ItemsSource = _store.History.ToList() };
        var histCopy = new Button { Content = "Copiar código", Height = 38, Width = 130, Style = (Style)FindResource("OutlineButton") };
        var histDelete = new Button { Content = "Borrar", Height = 38, Width = 100, Margin = new Thickness(8, 0, 0, 0), Style = (Style)FindResource("OutlineButton") };
        var histRow = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 8, 0, 0) };
        histRow.Children.Add(histCopy);
        histRow.Children.Add(histDelete);

        void Refresh() => history.ItemsSource = _store.History.ToList();

        id.TextChanged += (_, _) =>
        {
            var ok = CodeGenerator.IsValidId(id.Text);
            generate.IsEnabled = ok;
            error.Visibility = id.Text.Length > 0 && !ok ? Visibility.Visible : Visibility.Collapsed;
            result.Visibility = Visibility.Collapsed;
        };
        app.SelectionChanged += (_, _) => result.Visibility = Visibility.Collapsed;

        generate.Click += (_, _) =>
        {
            var target = (TargetApp)app.SelectedItem;
            var code = CodeGenerator.Generate(_store.Secret, target, id.Text);
            codeLabel.Text = $"Código para {target.Label}";
            codeText.Text = code;
            result.Visibility = Visibility.Visible;
            _store.History.Insert(0, new Entry(client.Text.Trim(), target.Label, CodeGenerator.FormatId(id.Text), code, DateTime.Now));
            if (_store.History.Count > 100) _store.History.RemoveRange(100, _store.History.Count - 100);
            _store.Save();
            Refresh();
            Fx.StaggerIn(result);
        };
        void Copy(string text) { try { Clipboard.SetText(text); } catch { } }
        copy.Click += (_, _) => Copy(codeText.Text);
        histCopy.Click += (_, _) => { if (history.SelectedItem is Entry e) Copy(e.Code); };
        histDelete.Click += (_, _) =>
        {
            if (history.SelectedItem is not Entry e) return;
            _store.History.Remove(e);
            _store.Save();
            Refresh();
        };

        var change = new Button { Content = "Cambiar clave maestra", Height = 38, Margin = new Thickness(0, 18, 0, 0), Style = (Style)FindResource("OutlineButton") };
        change.Click += (_, _) => ShowPanel(true);

        Label("Aplicación"); panel.Children.Add(app);
        Label("Cliente (opcional)"); panel.Children.Add(client);
        Label("ID de dispositivo del cliente", 10); panel.Children.Add(id);
        panel.Children.Add(error);
        panel.Children.Add(generate);
        panel.Children.Add(result);
        var h = Text("Historial", 15, bold: true);
        h.Margin = new Thickness(0, 22, 0, 0);
        panel.Children.Add(h);
        panel.Children.Add(history);
        panel.Children.Add(histRow);
        panel.Children.Add(change);
        Credits(panel);
        return panel;

        void Label(string text, double top = 0)
        {
            var l = Text(text, 12, "TextDim");
            l.Margin = new Thickness(0, top, 0, 4);
            panel.Children.Add(l);
        }
    }
}
