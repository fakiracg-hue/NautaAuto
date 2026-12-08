import SwiftUI

// Paleta JCell: azul, morado y cian sobre azul noche (la misma que JCell APN).
extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

private let jBlue = Color(hex: 0x3D8BFF)
private let jPurple = Color(hex: 0x7C4DFF)
private let jCyan = Color(hex: 0x22E5FF)
private let textMain = Color(hex: 0xEAF0FF)
private let textDim = Color(hex: 0x93A0C8)
private let stateOk = Color(hex: 0x3DDC97)
private let stateWarn = Color(hex: 0xFFB74D)
private let stateErr = Color(hex: 0xFF5370)

/// Fondo degradado azul noche.
private struct JBackground: View {
    var body: some View {
        LinearGradient(colors: [Color(hex: 0x070B1F), Color(hex: 0x0E1440), Color(hex: 0x1B1052)],
                       startPoint: .top, endPoint: .bottom)
            .ignoresSafeArea()
    }
}

/// Tarjeta translúcida con borde cian.
private struct GlassCard: ViewModifier {
    func body(content: Content) -> some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(Color(hex: 0x111833).opacity(0.8))
            .cornerRadius(20)
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(jCyan.opacity(0.27), lineWidth: 1))
    }
}

private extension View {
    func glassCard() -> some View { modifier(GlassCard()) }
    func staggerIn(_ index: Int) -> some View { modifier(StaggerIn(index: index)) }
}

/// Entrada escalonada: fundido y subida suave según la posición.
private struct StaggerIn: ViewModifier {
    let index: Int
    @State private var shown = false
    func body(content: Content) -> some View {
        content
            .opacity(shown ? 1 : 0)
            .offset(y: shown ? 0 : 30)
            .onAppear { withAnimation(.easeOut(duration: 0.45).delay(0.07 * Double(index))) { shown = true } }
    }
}

private struct GradientButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var enabled
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .foregroundColor(.white)
            .frame(maxWidth: .infinity, minHeight: 56)
            .background(LinearGradient(colors: [jBlue, jPurple], startPoint: .leading, endPoint: .trailing))
            .cornerRadius(16)
            .opacity(enabled ? 1 : 0.4)
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.easeOut(duration: 0.15), value: configuration.isPressed)
    }
}

private struct OutlineButtonStyle: ButtonStyle {
    var tint: Color = jCyan
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.subheadline.weight(.semibold))
            .foregroundColor(tint)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(Color.white.opacity(configuration.isPressed ? 0.12 : 0.07))
            .cornerRadius(16)
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(tint.opacity(0.53), lineWidth: 1))
    }
}

/// Opción seleccionable en forma de pastilla.
private struct JChip: View {
    let text: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(text)
                .font(.footnote.weight(.semibold))
                .foregroundColor(selected ? .white : jCyan)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(
                    ZStack {
                        if selected { LinearGradient(colors: [jBlue, jPurple], startPoint: .leading, endPoint: .trailing) }
                        else { Color.white.opacity(0.07) }
                    })
                .cornerRadius(12)
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(jCyan.opacity(selected ? 0 : 0.4), lineWidth: 1))
        }
    }
}

/// Sacudida horizontal para señalar un error.
private struct Shake: GeometryEffect {
    var shakes: CGFloat
    var animatableData: CGFloat {
        get { shakes }
        set { shakes = newValue }
    }
    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: 12 * sin(shakes * .pi * 4), y: 0))
    }
}

/// Campo de texto oscuro con borde cian.
private struct JField: ViewModifier {
    func body(content: Content) -> some View {
        content
            .padding(12)
            .foregroundColor(textMain)
            .accentColor(jCyan)
            .background(Color(hex: 0x1A2347))
            .cornerRadius(12)
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(jCyan.opacity(0.4), lineWidth: 1))
    }
}

/// Anillo de estado: gira mientras conecta y se cierra con el icono en los demás estados.
private struct StatusRing: View {
    let indicator: Indicator
    let color: Color
    let symbol: String
    @State private var spin = false
    @State private var fill: CGFloat = 0

    private var connecting: Bool { indicator == .connecting }

    var body: some View {
        ZStack {
            Circle().stroke(Color.white.opacity(0.13), lineWidth: 10)
            if connecting {
                Circle().trim(from: 0, to: 0.75)
                    .stroke(
                        AngularGradient(gradient: Gradient(colors: [jPurple, jCyan]), center: .center,
                                        startAngle: .degrees(0), endAngle: .degrees(270)),
                        style: StrokeStyle(lineWidth: 10, lineCap: .round))
                    .rotationEffect(.degrees(spin ? 360 : 0))
            } else {
                Circle().trim(from: 0, to: fill)
                    .stroke(color.opacity(0.25), style: StrokeStyle(lineWidth: 22, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                Circle().trim(from: 0, to: fill)
                    .stroke(color, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                    .rotationEffect(.degrees(-90))
            }
            Image(systemName: symbol).font(.system(size: 52)).foregroundColor(color)
        }
        .frame(width: 160, height: 160)
        .padding(10)
        .onAppear { update() }
        .onChange(of: indicator) { _ in update() }
    }

    private func update() {
        if connecting {
            fill = 0
            withAnimation(nil) { spin = false }
            withAnimation(.linear(duration: 1.3).repeatForever(autoreverses: false)) { spin = true }
        } else {
            withAnimation(nil) { spin = false; fill = 0 }
            withAnimation(.easeOut(duration: 0.7)) { fill = 1 }
        }
    }
}

struct ActivationView: View {
    @ObservedObject var model: AppModel
    @State private var key = ""
    @State private var attempts: CGFloat = 0

    var body: some View {
        ZStack {
            JBackground()
            ScrollView {
                VStack(spacing: 14) {
                    Image("logo_mark").resizable().scaledToFit().frame(width: 150, height: 150).staggerIn(0)
                    Text("NautaAuto").font(.largeTitle.bold()).foregroundColor(textMain).staggerIn(1)
                    Text("ACTIVACIÓN").font(.subheadline.weight(.semibold)).tracking(4).foregroundColor(jCyan).staggerIn(2)
                    Text("Introduzca la clave de activación que le entregó JCell.")
                        .multilineTextAlignment(.center).foregroundColor(textDim)
                        .padding(.top, 12).staggerIn(3)
                    TextField("Clave de activación", text: $key)
                        .modifier(JField())
                        .autocapitalization(.allCharacters)
                        .disableAutocorrection(true)
                        .modifier(Shake(shakes: attempts))
                        .staggerIn(4)
                    if model.activationError {
                        Text("Clave incorrecta").foregroundColor(stateErr).font(.footnote)
                    }
                    Button("Activar") {
                        model.activate(key)
                        if !model.activated { withAnimation(.linear(duration: 0.45)) { attempts += 1 } }
                    }
                    .buttonStyle(GradientButtonStyle())
                    .disabled(key.trimmingCharacters(in: .whitespaces).isEmpty)
                    .staggerIn(5)
                    Text("Desarrollada y distribuida por JCell Taller de Telefonía Móvil.\nCreador: Adiel Chirolde García.")
                        .font(.caption).multilineTextAlignment(.center).foregroundColor(textDim)
                        .padding(.top, 32)
                }
                .padding(28)
            }
        }
    }
}

struct HomeView: View {
    @ObservedObject var model: AppModel
    @State private var user = ""
    @State private var password = ""
    @State private var editing = false

    private var color: Color {
        switch model.indicator {
        case .connected: return stateOk
        case .connecting: return jCyan
        case .error: return stateErr
        case .disconnected: return stateWarn
        }
    }

    private var symbol: String {
        switch model.indicator {
        case .connected, .connecting: return "wifi"
        case .disconnected: return "wifi.slash"
        case .error: return "exclamationmark.triangle.fill"
        }
    }

    var body: some View {
        ZStack {
            JBackground()
            ScrollView {
                VStack(spacing: 16) {
                    header.staggerIn(0)
                    statusArea.staggerIn(1)
                    actions.staggerIn(2)
                    settings.staggerIn(3)
                    logCard.staggerIn(4)
                    aboutCard.staggerIn(5)
                }
                .padding(16)
            }
        }
        .onAppear { user = model.savedUser; editing = !model.hasCredentials }
    }

    private var header: some View {
        HStack(spacing: 12) {
            Image("logo_mark").resizable().scaledToFit().frame(width: 72, height: 72)
                .accessibilityLabel("Logo de JCell Taller de Celulares")
            VStack(alignment: .leading, spacing: 2) {
                Text("NautaAuto").font(.largeTitle.bold()).foregroundColor(textMain)
                Text(model.savedUser.isEmpty ? "Configure su cuenta Nauta" : model.savedUser)
                    .foregroundColor(jCyan)
            }
            Spacer()
        }
    }

    private var statusArea: some View {
        VStack(spacing: 12) {
            StatusRing(indicator: model.indicator, color: color, symbol: symbol)
            Text(model.indicator.rawValue).font(.title2.bold()).foregroundColor(color)
            if !model.detail.isEmpty {
                Text(model.detail).multilineTextAlignment(.center).foregroundColor(textDim)
            }
            VStack(spacing: 2) {
                Text("Tiempo restante (última consulta)").font(.caption).foregroundColor(textDim)
                Text(model.timeLeft).font(.title.bold().monospacedDigit()).foregroundColor(jCyan)
            }
            .frame(maxWidth: .infinity)
            .glassCard()
        }
        .animation(.easeInOut, value: model.indicator)
    }

    private var actions: some View {
        VStack(spacing: 10) {
            Button { model.connect() } label: {
                Label("Conectar ahora", systemImage: "bolt.fill")
            }
            .buttonStyle(GradientButtonStyle())
            .disabled(!model.hasCredentials || model.indicator == .connecting)
            Button("Desconectar") { model.disconnect() }
                .buttonStyle(OutlineButtonStyle())
        }
    }

    private var settings: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Reconexión automática siempre activa").font(.headline).foregroundColor(textMain)
            Text("Funciona con la app abierta; la pantalla no se apaga sola. La sesión abierta consume tiempo.")
                .font(.caption).foregroundColor(textDim)
            Toggle("Avisos de voz y notificación", isOn: Binding(
                get: { model.voice }, set: { model.setVoice($0) }))
                .toggleStyle(SwitchToggleStyle(tint: jPurple))
                .foregroundColor(textMain)
            Text("Avisar cuando quede poco tiempo").font(.headline).foregroundColor(textMain)
            HStack(spacing: 8) {
                ForEach([0, 5, 10, 15, 30], id: \.self) { m in
                    JChip(text: m == 0 ? "No" : "\(m) min", selected: model.warnMinutes == m) { model.setWarnMinutes(m) }
                }
            }
            Text("Aviso con notificación y voz, una sola vez por sesión.").font(.caption).foregroundColor(textDim)
            Button(editing ? "Ocultar ajustes" : "Ajustes de la cuenta") { withAnimation { editing.toggle() } }
                .foregroundColor(jCyan)
            if editing {
                if !model.accounts.isEmpty {
                    Text("Cuentas guardadas").font(.headline).foregroundColor(textMain)
                    ForEach(model.accounts, id: \.self) { name in
                        HStack {
                            Text(name).lineLimit(1).foregroundColor(name == model.savedUser ? jCyan : textMain)
                            Spacer()
                            if name == model.savedUser {
                                Text("En uso").font(.caption).foregroundColor(stateOk)
                            } else {
                                Button("Usar") { model.selectAccount(name) }.foregroundColor(jCyan)
                            }
                            Button("Quitar") { model.removeAccount(name) }.foregroundColor(stateErr)
                        }
                    }
                    Text("Si una cuenta se queda sin tiempo o saldo, la app pasa sola a la siguiente.")
                        .font(.caption).foregroundColor(textDim)
                }
                Text(model.accounts.isEmpty ? "Cuenta Nauta" : "Agregar o actualizar una cuenta")
                    .font(.headline).foregroundColor(textMain)
                TextField("usuario@nauta.com.cu", text: $user)
                    .modifier(JField())
                    .keyboardType(.emailAddress)
                    .autocapitalization(.none)
                    .disableAutocorrection(true)
                SecureField(model.hasCredentials ? "Contraseña (en blanco conserva la guardada)" : "Contraseña", text: $password)
                    .modifier(JField())
                Button("Guardar cuenta") { model.save(user: user, password: password); password = ""; editing = false }
                    .buttonStyle(GradientButtonStyle())
                Button("Borrar todas las cuentas") { model.forget(); user = ""; password = "" }
                    .buttonStyle(OutlineButtonStyle(tint: stateErr))
            }
            Text(model.certInfo).font(.caption).foregroundColor(textDim)
        }
        .glassCard()
    }

    private var logCard: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Registro de eventos").font(.headline).foregroundColor(textMain)
            if model.log.isEmpty { Text("Sin eventos todavía").font(.caption).foregroundColor(textDim) }
            ForEach(Array(model.log.prefix(30).enumerated()), id: \.offset) { _, line in
                Text(line).font(.caption).foregroundColor(textDim)
            }
        }
        .glassCard()
    }

    /// Créditos de la aplicación.
    private var aboutCard: some View {
        VStack(spacing: 6) {
            Image("logo_full").resizable().scaledToFit().frame(width: 140, height: 140)
            Text("Desarrollada y distribuida por JCell Taller de Telefonía Móvil.")
                .multilineTextAlignment(.center).foregroundColor(textDim)
            Text("Creador: Adiel Chirolde García.").font(.headline).foregroundColor(textMain)
        }
        .frame(maxWidth: .infinity)
        .glassCard()
    }
}
