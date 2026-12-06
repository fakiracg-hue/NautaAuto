import SwiftUI

private let brandBlue = Color(red: 0.145, green: 0.388, blue: 0.922)
private let brandPurple = Color(red: 0.416, green: 0.247, blue: 0.878)

struct ActivationView: View {
    @ObservedObject var model: AppModel
    @State private var key = ""

    var body: some View {
        VStack(spacing: 16) {
            Spacer()
            Image("logo_full").resizable().scaledToFit().frame(width: 160, height: 160)
            Text("NautaAuto").font(.largeTitle.bold())
            Text("Introduzca la clave de activación")
            TextField("Clave de activación", text: $key)
                .textFieldStyle(.roundedBorder)
                .autocapitalization(.allCharacters)
                .disableAutocorrection(true)
            if model.activationError { Text("Clave incorrecta").foregroundColor(.red) }
            Button("Activar") { model.activate(key) }
                .buttonStyle(.borderedProminent)
                .disabled(key.trimmingCharacters(in: .whitespaces).isEmpty)
            Spacer()
        }
        .padding(24)
    }
}

struct HomeView: View {
    @ObservedObject var model: AppModel
    @State private var user = ""
    @State private var password = ""
    @State private var editing = false

    private var color: Color {
        switch model.indicator {
        case .connected: return Color(red: 0, green: 0.41, blue: 0.36)
        case .connecting: return .orange
        case .error: return .red
        case .disconnected: return .gray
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
        ScrollView {
            VStack(spacing: 16) {
                header
                statusCard
                actions
                settings
                logCard
                aboutCard
            }
            .padding(.bottom, 24)
        }
        .background(Color(.systemGroupedBackground).ignoresSafeArea())
        .onAppear { user = model.savedUser; editing = !model.hasCredentials }
    }

    /// Encabezado con degradado y el logo de JCell sobre una insignia blanca.
    private var header: some View {
        HStack(spacing: 16) {
            Image("logo_mark")
                .resizable().scaledToFit()
                .padding(6)
                .frame(width: 72, height: 72)
                .background(Color.white)
                .cornerRadius(20)
                .accessibilityLabel("Logo de JCell Taller de Celulares")
            VStack(alignment: .leading, spacing: 4) {
                Text("NautaAuto").font(.largeTitle.bold()).foregroundColor(.white)
                Text(model.savedUser.isEmpty ? "Configure su cuenta Nauta" : model.savedUser)
                    .foregroundColor(.white.opacity(0.9))
            }
            Spacer()
        }
        .padding(24)
        .background(
            LinearGradient(colors: [brandBlue, brandPurple], startPoint: .topLeading, endPoint: .bottomTrailing)
                .clipShape(RoundedRectangle(cornerRadius: 28))
                .ignoresSafeArea(edges: .top)
        )
    }

    private var statusCard: some View {
        VStack(spacing: 12) {
            ZStack {
                Circle().fill(color.opacity(0.15)).frame(width: 96, height: 96)
                if model.indicator == .connecting { ProgressView().scaleEffect(2).tint(color) }
                Image(systemName: symbol).font(.system(size: 40)).foregroundColor(color)
            }
            Text(model.indicator.rawValue).font(.title2.bold()).foregroundColor(color)
            if !model.detail.isEmpty {
                Text(model.detail).multilineTextAlignment(.center).foregroundColor(.secondary)
            }
            VStack(spacing: 2) {
                Text("Tiempo restante").font(.caption)
                Text(model.timeLeft).font(.title.bold().monospacedDigit())
            }
            .frame(maxWidth: .infinity)
            .padding(12)
            .background(Color(.tertiarySystemGroupedBackground))
            .cornerRadius(16)
        }
        .padding(20)
        .background(Color(.secondarySystemGroupedBackground))
        .cornerRadius(24)
        .padding(.horizontal, 16)
        .animation(.easeInOut, value: model.indicator)
    }

    private var actions: some View {
        VStack(spacing: 8) {
            Button { model.connect() } label: {
                Label("Conectar ahora", systemImage: "bolt.fill").frame(maxWidth: .infinity, minHeight: 36)
            }
            .buttonStyle(.borderedProminent)
            .disabled(!model.hasCredentials || model.indicator == .connecting)
            Button("Desconectar (pausa de 10 min)") { model.disconnect() }
        }
        .padding(.horizontal, 16)
    }

    private var settings: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Reconexión automática siempre activa").font(.headline)
            Text("Funciona con la app abierta; la pantalla no se apaga sola. La sesión abierta consume tiempo.")
                .font(.caption).foregroundColor(.secondary)
            Toggle("Avisos de voz y notificación", isOn: Binding(
                get: { model.voice }, set: { model.setVoice($0) }))
            Button(editing ? "Ocultar ajustes" : "Ajustes de la cuenta") { editing.toggle() }
            if editing {
                TextField("usuario@nauta.com.cu", text: $user)
                    .textFieldStyle(.roundedBorder)
                    .keyboardType(.emailAddress)
                    .autocapitalization(.none)
                    .disableAutocorrection(true)
                SecureField(model.hasCredentials ? "Contraseña (en blanco conserva la guardada)" : "Contraseña", text: $password)
                    .textFieldStyle(.roundedBorder)
                HStack {
                    Button("Guardar") { model.save(user: user, password: password); password = ""; editing = false }
                        .buttonStyle(.borderedProminent)
                    Button("Borrar", role: .destructive) { model.forget(); user = ""; password = "" }
                }
            }
            Text(model.certInfo).font(.caption).foregroundColor(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(Color(.secondarySystemGroupedBackground))
        .cornerRadius(20)
        .padding(.horizontal, 16)
    }

    private var logCard: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Registro de eventos").font(.headline)
            if model.log.isEmpty { Text("Sin eventos todavía").font(.caption) }
            ForEach(Array(model.log.prefix(30).enumerated()), id: \.offset) { _, line in
                Text(line).font(.caption)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(Color(.secondarySystemGroupedBackground))
        .cornerRadius(20)
        .padding(.horizontal, 16)
    }

    /// Créditos de la aplicación.
    private var aboutCard: some View {
        VStack(spacing: 6) {
            Image("logo_full").resizable().scaledToFit().frame(width: 140, height: 140)
            Text("Aplicación desarrollada y distribuida por JCell Taller de Telefonía Móvil")
                .multilineTextAlignment(.center)
            Text("Creador: Adiel Chirolde García").font(.headline)
        }
        .frame(maxWidth: .infinity)
        .padding(16)
        .background(Color(.secondarySystemGroupedBackground))
        .cornerRadius(20)
        .padding(.horizontal, 16)
    }
}
