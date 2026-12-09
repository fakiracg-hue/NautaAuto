// Clave maestra de activación. En CI se reemplaza con el secreto ACTIVATION_SECRET de GitHub.
// Esta es la clave de desarrollo PÚBLICA: no es segura para repartir.
enum ActivationSecret {
    static let key = "JCELL-DEV-KEY"
}
