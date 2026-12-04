package org.iesalandalus.programacion.tallermecanico.modelo.negocio.mysql;

import org.iesalandalus.programacion.tallermecanico.modelo.TallerMecanicoExcepcion;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Vehiculo;
import org.iesalandalus.programacion.tallermecanico.modelo.negocio.IVehiculos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Vehiculos implements IVehiculos {

    private static final String SQL_SELECCIONAR_TODOS = "SELECT marca, modelo, matricula FROM vehiculo ORDER BY marca, modelo, matricula";
    private static final String SQL_SELECCIONAR_UNO = "SELECT marca, modelo, matricula FROM vehiculo WHERE matricula = ?";
    private static final String SQL_INSERTAR = "INSERT INTO vehiculo (marca, modelo, matricula) VALUES (?, ?, ?)";
    private static final String SQL_BORRAR = "DELETE FROM vehiculo WHERE matricula = ?";

    private static Vehiculos instancia;
    private Connection conexion;

    private Vehiculos() {
    }

    static Vehiculos getInstancia() {
        if (instancia == null) {
            instancia = new Vehiculos();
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

    private Vehiculo getVehiculo(ResultSet resultado) throws SQLException {
        return new Vehiculo(resultado.getString("marca"), resultado.getString("modelo"), resultado.getString("matricula"));
    }

    @Override
    public List<Vehiculo> get() {
        comprobarConexion();
        List<Vehiculo> vehiculos = new ArrayList<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_SELECCIONAR_TODOS);
             ResultSet resultado = sentencia.executeQuery()) {
            while (resultado.next()) {
                vehiculos.add(getVehiculo(resultado));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(String.format("No se ha podido obtener la lista de vehículos: %s", e.getMessage()), e);
        }
        return vehiculos;
    }

    @Override
    public void insertar(Vehiculo vehiculo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(vehiculo, "No se puede insertar un vehículo nulo.");
        if (buscar(vehiculo) != null) {
            throw new TallerMecanicoExcepcion("Ya existe un vehículo con esa matrícula.");
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR)) {
            sentencia.setString(1, vehiculo.marca());
            sentencia.setString(2, vehiculo.modelo());
            sentencia.setString(3, vehiculo.matricula());
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(String.format("No se ha podido insertar el vehículo: %s", e.getMessage()));
        }
    }

    @Override
    public Vehiculo buscar(Vehiculo vehiculo) {
        Objects.requireNonNull(vehiculo, "No se puede buscar un vehículo nulo.");
        comprobarConexion();
        Vehiculo vehiculoEncontrado = null;
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_SELECCIONAR_UNO)) {
            sentencia.setString(1, vehiculo.matricula());
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    vehiculoEncontrado = getVehiculo(resultado);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(String.format("No se ha podido buscar el vehículo: %s", e.getMessage()), e);
        }
        return vehiculoEncontrado;
    }

    @Override
    public void borrar(Vehiculo vehiculo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(vehiculo, "No se puede borrar un vehículo nulo.");
        if (buscar(vehiculo) == null) {
            throw new TallerMecanicoExcepcion("No existe ningún vehículo con esa matrícula.");
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_BORRAR)) {
            sentencia.setString(1, vehiculo.matricula());
            sentencia.executeUpdate();
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new TallerMecanicoExcepcion("No se puede borrar el vehículo porque tiene trabajos.");
        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(String.format("No se ha podido borrar el vehículo: %s", e.getMessage()));
        }
    }
}