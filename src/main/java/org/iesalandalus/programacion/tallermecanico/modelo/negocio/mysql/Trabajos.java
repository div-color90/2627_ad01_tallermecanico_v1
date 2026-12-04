package org.iesalandalus.programacion.tallermecanico.modelo.negocio.mysql;

import org.iesalandalus.programacion.tallermecanico.modelo.TallerMecanicoExcepcion;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.*;
import org.iesalandalus.programacion.tallermecanico.modelo.negocio.ITrabajos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class Trabajos implements ITrabajos {

    private static final String SQL_BASE = "SELECT t.tipo, t.fecha_inicio, t.fecha_fin, t.horas, t.precio_material, "
            + "c.nombre, c.dni, c.telefono, v.marca, v.modelo, v.matricula "
            + "FROM trabajo t "
            + "JOIN cliente c ON t.cliente = c.dni "
            + "JOIN vehiculo v ON t.vehiculo = v.matricula ";
    private static final String SQL_SELECCIONAR_TODOS = SQL_BASE + "ORDER BY t.fecha_inicio, c.nombre";
    private static final String SQL_SELECCIONAR_CLIENTE = SQL_BASE + "WHERE t.cliente = ? ORDER BY t.fecha_inicio";
    private static final String SQL_SELECCIONAR_VEHICULO = SQL_BASE + "WHERE t.vehiculo = ? ORDER BY t.fecha_inicio";
    private static final String SQL_SELECCIONAR_ABIERTO = SQL_BASE + "WHERE t.vehiculo = ? AND t.fecha_fin IS NULL";
    private static final String SQL_SELECCIONAR_UNO = SQL_BASE + "WHERE t.cliente = ? AND t.vehiculo = ? AND t.fecha_inicio = ?";
    private static final String SQL_ESTADISTICAS = "SELECT tipo, COUNT(*) AS total FROM trabajo "
            + "WHERE MONTH(fecha_inicio) = ? AND YEAR(fecha_inicio) = ? GROUP BY tipo";
    private static final String SQL_INSERTAR = "INSERT INTO trabajo (tipo, cliente, vehiculo, fecha_inicio, fecha_fin, horas, precio_material) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_ACTUALIZAR = "UPDATE trabajo SET fecha_fin = ?, horas = ?, precio_material = ? "
            + "WHERE cliente = ? AND vehiculo = ? AND fecha_inicio = ?";
    private static final String SQL_BORRAR = "DELETE FROM trabajo WHERE cliente = ? AND vehiculo = ? AND fecha_inicio = ?";

    private static Trabajos instancia;
    private Connection conexion;

    private Trabajos() {
    }

    static Trabajos getInstancia() {
        if (instancia == null) {
            instancia = new Trabajos();
        }
        return instancia;
    }

    @Override
    public void comenzar() {
        conexion = MySQL.getConexion();
    }

    @Override
    public void terminar() {
        MySQL.cerrarConexion();
        conexion = null;
    }

    private void comprobarConexion() {
        if (conexion == null) {
            throw new IllegalStateException("No hay conexión con la base de datos.");
        }
    }

    private java.sql.Date aFechaSql(LocalDate fecha) {
        return (fecha == null) ? null : java.sql.Date.valueOf(fecha);
    }

    private float getPrecioMaterial(Trabajo trabajo) {
        return (trabajo instanceof Mecanico mecanico) ? mecanico.getPrecioMaterial() : 0;
    }

    private Trabajo getTrabajo(ResultSet resultado) throws SQLException, TallerMecanicoExcepcion {
        Cliente cliente = new Cliente(resultado.getString("nombre"), resultado.getString("dni"), resultado.getString("telefono"));
        Vehiculo vehiculo = new Vehiculo(resultado.getString("marca"), resultado.getString("modelo"), resultado.getString("matricula"));
        LocalDate fechaInicio = resultado.getDate("fecha_inicio").toLocalDate();
        Trabajo trabajo;
        if (TipoTrabajo.valueOf(resultado.getString("tipo")) == TipoTrabajo.REVISION) {
            trabajo = new Revision(cliente, vehiculo, fechaInicio);
        } else {
            Mecanico mecanico = new Mecanico(cliente, vehiculo, fechaInicio);
            float precioMaterial = resultado.getFloat("precio_material");
            if (precioMaterial > 0) {
                mecanico.anadirPrecioMaterial(precioMaterial);
            }
            trabajo = mecanico;
        }
        int horas = resultado.getInt("horas");
        if (horas > 0) {
            trabajo.anadirHoras(horas);
        }
        java.sql.Date fechaFin = resultado.getDate("fecha_fin");
        if (fechaFin != null) {
            trabajo.cerrar(fechaFin.toLocalDate());
        }
        return trabajo;
    }

    private List<Trabajo> obtenerLista(String sql, String parametro) {
        comprobarConexion();
        List<Trabajo> trabajos = new ArrayList<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            if (parametro != null) {
                sentencia.setString(1, parametro);
            }
            try (ResultSet resultado = sentencia.executeQuery()) {
                while (resultado.next()) {
                    trabajos.add(getTrabajo(resultado));
                }
            }
        } catch (SQLException | TallerMecanicoExcepcion e) {
            throw new IllegalStateException(String.format("No se han podido obtener los trabajos: %s", e.getMessage()), e);
        }
        return trabajos;
    }

    @Override
    public List<Trabajo> get() {
        return obtenerLista(SQL_SELECCIONAR_TODOS, null);
    }

    @Override
    public List<Trabajo> get(Cliente cliente) {
        Objects.requireNonNull(cliente, "El cliente no puede ser nulo.");
        return obtenerLista(SQL_SELECCIONAR_CLIENTE, cliente.getDni());
    }

    @Override
    public List<Trabajo> get(Vehiculo vehiculo) {
        Objects.requireNonNull(vehiculo, "El vehículo no puede ser nulo.");
        return obtenerLista(SQL_SELECCIONAR_VEHICULO, vehiculo.matricula());
    }

    @Override
    public Map<TipoTrabajo, Integer> getEstadisticasMensuales(LocalDate mes) {
        Objects.requireNonNull(mes, "El mes no puede ser nulo.");
        comprobarConexion();
        Map<TipoTrabajo, Integer> estadisticas = inicializarEstadisticas();
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ESTADISTICAS)) {
            sentencia.setInt(1, mes.getMonthValue());
            sentencia.setInt(2, mes.getYear());
            try (ResultSet resultado = sentencia.executeQuery()) {
                while (resultado.next()) {
                    estadisticas.put(TipoTrabajo.valueOf(resultado.getString("tipo")), resultado.getInt("total"));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(String.format("No se han podido obtener las estadísticas: %s", e.getMessage()), e);
        }
        return estadisticas;
    }

    private Map<TipoTrabajo, Integer> inicializarEstadisticas() {
        Map<TipoTrabajo, Integer> estadisticas = new EnumMap<>(TipoTrabajo.class);
        for (TipoTrabajo tipoTrabajo : TipoTrabajo.values()) {
            estadisticas.put(tipoTrabajo, 0);
        }
        return estadisticas;
    }

    @Override
    public void insertar(Trabajo trabajo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo, "No se puede insertar un trabajo nulo.");
        comprobarTrabajo(get(), trabajo.getCliente(), trabajo.getVehiculo(), trabajo.getFechaInicio());
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR)) {
            sentencia.setString(1, TipoTrabajo.get(trabajo).name());
            sentencia.setString(2, trabajo.getCliente().getDni());
            sentencia.setString(3, trabajo.getVehiculo().matricula());
            sentencia.setDate(4, aFechaSql(trabajo.getFechaInicio()));
            sentencia.setDate(5, aFechaSql(trabajo.getFechaFin()));
            sentencia.setInt(6, trabajo.getHoras());
            sentencia.setFloat(7, getPrecioMaterial(trabajo));
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(String.format("No se ha podido insertar el trabajo: %s", e.getMessage()));
        }
    }

    private void comprobarTrabajo(List<Trabajo> trabajos, Cliente cliente, Vehiculo vehiculo, LocalDate fechaInicio) throws TallerMecanicoExcepcion {
        for (Trabajo trabajo : trabajos) {
            if (!trabajo.estaCerrado()) {
                if (trabajo.getCliente().equals(cliente)) {
                    throw new TallerMecanicoExcepcion("El cliente tiene otro trabajo en curso.");
                } else if (trabajo.getVehiculo().equals(vehiculo)) {
                    throw new TallerMecanicoExcepcion("El vehículo está actualmente en el taller.");
                }
            } else {
                if (trabajo.getCliente().equals(cliente) && !fechaInicio.isAfter(trabajo.getFechaFin())) {
                    throw new TallerMecanicoExcepcion("El cliente tiene otro trabajo posterior.");
                } else if (trabajo.getVehiculo().equals(vehiculo) && !fechaInicio.isAfter(trabajo.getFechaFin())) {
                    throw new TallerMecanicoExcepcion("El vehículo tiene otro trabajo posterior.");
                }
            }
        }
    }

    private void actualizar(Trabajo trabajo) throws TallerMecanicoExcepcion {
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR)) {
            sentencia.setDate(1, aFechaSql(trabajo.getFechaFin()));
            sentencia.setInt(2, trabajo.getHoras());
            sentencia.setFloat(3, getPrecioMaterial(trabajo));
            sentencia.setString(4, trabajo.getCliente().getDni());
            sentencia.setString(5, trabajo.getVehiculo().matricula());
            sentencia.setDate(6, aFechaSql(trabajo.getFechaInicio()));
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(String.format("No se ha podido actualizar el trabajo: %s", e.getMessage()));
        }
    }

    private Trabajo getTrabajoAbierto(Vehiculo vehiculo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(vehiculo, "No puedo operar sobre un vehículo nulo.");
        List<Trabajo> trabajosAbiertos = obtenerLista(SQL_SELECCIONAR_ABIERTO, vehiculo.matricula());
        if (trabajosAbiertos.isEmpty()) {
            throw new TallerMecanicoExcepcion("No existe ningún trabajo abierto para dicho vehículo.");
        }
        return trabajosAbiertos.get(0);
    }

    @Override
    public Trabajo anadirHoras(Trabajo trabajo, int horas) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo, "No puedo añadir horas a un trabajo nulo.");
        Trabajo trabajoEncontrado = getTrabajoAbierto(trabajo.getVehiculo());
        trabajoEncontrado.anadirHoras(horas);
        actualizar(trabajoEncontrado);
        return trabajoEncontrado;
    }

    @Override
    public Trabajo anadirPrecioMaterial(Trabajo trabajo, float precioMaterial) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo, "No puedo añadir precio del material a un trabajo nulo.");
        Trabajo trabajoEncontrado = getTrabajoAbierto(trabajo.getVehiculo());
        if (trabajoEncontrado instanceof Mecanico mecanico) {
            mecanico.anadirPrecioMaterial(precioMaterial);
        } else {
            throw new TallerMecanicoExcepcion("No se puede añadir precio al material para este tipo de trabajos.");
        }
        actualizar(trabajoEncontrado);
        return trabajoEncontrado;
    }

    @Override
    public Trabajo cerrar(Trabajo trabajo, LocalDate fechaFin) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo, "No puedo cerrar un trabajo nulo.");
        Trabajo trabajoEncontrado = getTrabajoAbierto(trabajo.getVehiculo());
        trabajoEncontrado.cerrar(fechaFin);
        actualizar(trabajoEncontrado);
        return trabajoEncontrado;
    }

    @Override
    public Trabajo buscar(Trabajo trabajo) {
        Objects.requireNonNull(trabajo, "No se puede buscar un trabajo nulo.");
        comprobarConexion();
        Trabajo trabajoEncontrado = null;
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_SELECCIONAR_UNO)) {
            sentencia.setString(1, trabajo.getCliente().getDni());
            sentencia.setString(2, trabajo.getVehiculo().matricula());
            sentencia.setDate(3, aFechaSql(trabajo.getFechaInicio()));
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    trabajoEncontrado = getTrabajo(resultado);
                }
            }
        } catch (SQLException | TallerMecanicoExcepcion e) {
            throw new IllegalStateException(String.format("No se ha podido buscar el trabajo: %s", e.getMessage()), e);
        }
        return trabajoEncontrado;
    }

    @Override
    public void borrar(Trabajo trabajo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo, "No se puede borrar un trabajo nulo.");
        if (buscar(trabajo) == null) {
            throw new TallerMecanicoExcepcion("No existe ningún trabajo igual.");
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_BORRAR)) {
            sentencia.setString(1, trabajo.getCliente().getDni());
            sentencia.setString(2, trabajo.getVehiculo().matricula());
            sentencia.setDate(3, aFechaSql(trabajo.getFechaInicio()));
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(String.format("No se ha podido borrar el trabajo: %s", e.getMessage()));
        }
    }
}