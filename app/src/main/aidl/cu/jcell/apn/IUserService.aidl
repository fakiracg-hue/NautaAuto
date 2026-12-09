package cu.jcell.apn;

// Servicio que Shizuku ejecuta con la identidad de "shell" (uid 2000), sin root.
interface IUserService {
    // Código reservado por Shizuku para cerrar el servicio
    void destroy() = 16777114;

    // Ejecuta un comando de shell. Devuelve "<código de salida>\n<salida>"
    String exec(String command) = 1;
}
