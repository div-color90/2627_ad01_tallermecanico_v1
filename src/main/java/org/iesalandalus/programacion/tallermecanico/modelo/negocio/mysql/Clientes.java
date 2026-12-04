package org.iesalandalus.programacion.tallermecanico.modelo.negocio.mysql;

import org.iesalandalus.programacion.tallermecanico.modelo.TallerMecanicoExcepcion;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Cliente;
import org.iesalandalus.programacion.tallermecanico.modelo.negocio.IClientes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Clientes implements IClientes {

    private static final String SQL_SELECCIONAR_TODOS = "SELECT nombre, dni, telefono FROM cliente ORDER BY nombre, dni";
    private static final String SQL_SELECCIONAR_UNO = "SELECT nombre, dni, telefono FROM cliente WHERE dni = ?";
    private static final String SQL_INSERTAR = "INSERT INTO cliente (nombre, dni, telefono) VALUES (?, ?, ?)";
    private static final String SQL_MODIFICAR = "UPDATE cliente SET nombre = ?, telefono = ? WHERE dni = ?";
    private static final String SQL_BORRAR = "DELETE FROM cliente WHERE dni = ?";

    private static Clientes instancia;
    private Connection conexion;

    private Clientes() {
    }

    static Clientes getInstancia() {
        if (instancia == null) {
            instancia = new Clientes();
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

    private Cliente getCliente(ResultSet resultado) throws SQLException {
        return new Cliente(resultado.getString("nombre"), resultado.getString("dni"), resultado.getString("telefono"));
    }

    @Override
    public List<Cliente> get() {
        comprobarConexion();
        List<Cliente> clientes = new ArrayList<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_SELECCIONAR_TODOS);
             ResultSet resultado = sentencia.executeQuery()) {
            while (resultado.next()) {
                clientes.add(getCliente(resultado));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(String.format("No se ha podido obtener la lista de clientes: %s", e.getMessage()), e);
        }
        return clientes;
    }

    @Override
    public void insertar(Cliente cliente) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(cliente, "No se puede insertar un cliente nulo.");
        if (buscar(cliente) != null) {
            throw new TallerMecanicoExcepcion("Ya existe un cliente con ese DNI.");
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_INSERTAR)) {
            sentencia.setString(1, cliente.getNombre());
            sentencia.setString(2, cliente.getDni());
            sentencia.setString(3, cliente.getTelefono());
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(String.format("No se ha podido insertar el cliente: %s", e.getMessage()));
        }
    }

    @Override
    public Cliente modificar(Cliente cliente, String nombre, String telefono) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(cliente, "No se puede modificar un cliente nulo.");
        Cliente clienteEncontrado = buscar(cliente);
        if (clienteEncontrado == null) {
            throw new TallerMecanicoExcepcion("No existe ningún cliente con ese DNI.");
        }
        if (nombre != null && !nombre.isBlank()) {
            clienteEncontrado.setNombre(nombre);
        }
        if (telefono != null && !telefono.isBlank()) {
            clienteEncontrado.setTelefono(telefono);
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_MODIFICAR)) {
            sentencia.setString(1, clienteEncontrado.getNombre());
            sentencia.setString(2, clienteEncontrado.getTelefono());
            sentencia.setString(3, clienteEncontrado.getDni());
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(String.format("No se ha podido modificar el cliente: %s", e.getMessage()));
        }
        return clienteEncontrado;
    }

    @Override
    public Cliente buscar(Cliente cliente) {
        Objects.requireNonNull(cliente, "No se puede buscar un cliente nulo.");
        comprobarConexion();
        Cliente clienteEncontrado = null;
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_SELECCIONAR_UNO)) {
            sentencia.setString(1, cliente.getDni());
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    clienteEncontrado = getCliente(resultado);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(String.format("No se ha podido buscar el cliente: %s", e.getMessage()), e);
        }
        return clienteEncontrado;
    }

    @Override
    public void borrar(Cliente cliente) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(cliente, "No se puede borrar un cliente nulo.");
        if (buscar(cliente) == null) {
            throw new TallerMecanicoExcepcion("No existe ningún cliente con ese DNI.");
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_BORRAR)) {
            sentencia.setString(1, cliente.getDni());
            sentencia.executeUpdate();
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new TallerMecanicoExcepcion("No se puede borrar el cliente porque tiene trabajos.");
        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(String.format("No se ha podido borrar el cliente: %s", e.getMessage()));
        }
    }
}