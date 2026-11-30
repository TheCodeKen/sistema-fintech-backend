function backend(variable, puertoPredeterminado) {
  const puerto = process.env[variable] || puertoPredeterminado;
  return { target: `http://127.0.0.1:${puerto}` };
}

module.exports = {
  '/api/usuarios': backend('PORT_8081', 8081),
  '/api/cuentas': backend('PORT_8082', 8082),
  '/api/transacciones': backend('PORT_8083', 8083),
  '/api/alertas': backend('PORT_8083', 8083),
  '/api/prestamos': backend('PORT_8084', 8084),
  '/api/auditoria': backend('PORT_8085', 8185),
};
