package tr.gov.gib.dbviewer.service;

import tr.gov.gib.dbviewer.model.ColumnInfo;
import tr.gov.gib.dbviewer.model.ConnectionSession;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.*;

@Service
public class MetadataService {

    public List<String> getSchemas(ConnectionSession session) throws SQLException {
        List<String> schemas = new ArrayList<>();
        String sql = "SELECT DISTINCT table_schema " +
                "FROM information_schema.role_table_grants " +
                "WHERE grantee = CURRENT_USER " +
                "AND privilege_type = 'SELECT' " +
                "AND table_schema NOT IN ('pg_catalog', 'information_schema', 'pg_toast') " +
                "UNION " +
                "SELECT DISTINCT table_schema " +
                "FROM information_schema.role_table_grants " +
                "WHERE grantee = 'PUBLIC' " +
                "AND privilege_type = 'SELECT' " +
                "AND table_schema NOT IN ('pg_catalog', 'information_schema', 'pg_toast') " +
                "ORDER BY table_schema";
        try (Connection conn = session.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) schemas.add(rs.getString(1));
        }
        if (schemas.isEmpty()) schemas = getFallbackSchemas(session);
        return schemas;
    }

    private List<String> getFallbackSchemas(ConnectionSession session) throws SQLException {
        List<String> schemas = new ArrayList<>();
        String sql = "SELECT schema_name " +
                "FROM information_schema.schemata " +
                "WHERE schema_name NOT IN ('pg_catalog', 'information_schema', 'pg_toast') " +
                "AND schema_name NOT LIKE 'pg_temp_%' " +
                "ORDER BY schema_name";
        try (Connection conn = session.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) schemas.add(rs.getString(1));
        }
        return schemas;
    }

    public List<String> getTables(ConnectionSession session, String schema) throws SQLException {
        List<String> tables = new ArrayList<>();
        String sql = "SELECT table_name " +
                "FROM information_schema.tables " +
                "WHERE table_schema = ? " +
                "AND table_type = 'BASE TABLE' " +
                "ORDER BY table_name";
        try (Connection conn = session.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, schema);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) tables.add(rs.getString(1));
            }
        }
        return tables;
    }

    public List<ColumnInfo> getColumns(ConnectionSession session, String schema, String table) throws SQLException {
        List<ColumnInfo> cols = new ArrayList<>();
        String sql = "SELECT column_name, data_type " +
                "FROM information_schema.columns " +
                "WHERE table_schema = ? AND table_name = ? " +
                "ORDER BY ordinal_position";
        try (Connection conn = session.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, schema);
            ps.setString(2, table);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    cols.add(new ColumnInfo(rs.getString(1), rs.getString(2)));
            }
        }
        return cols;
    }

    public static String safe(String id) {
        if (id == null || !id.matches("[\\w]+"))
            throw new IllegalArgumentException("Geçersiz alan adı: " + id);
        return id;
    }
}