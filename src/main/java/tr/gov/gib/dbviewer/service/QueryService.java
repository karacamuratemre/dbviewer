package tr.gov.gib.dbviewer.service;

import tr.gov.gib.dbviewer.model.ConnectionSession;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.*;

@Service
public class QueryService {

    public static final int PAGE_SIZE = 500;

    public List<Map<String, Object>> fetchData(
            ConnectionSession session,
            String schema, String table,
            Map<String, String> filters, int page) throws SQLException {

        String s = MetadataService.safe(schema);
        String t = MetadataService.safe(table);

        StringBuilder where = new StringBuilder();
        List<String> vals = new ArrayList<>();

        for (Map.Entry<String, String> e : filters.entrySet()) {
            String col = MetadataService.safe(e.getKey());
            String val = e.getValue();
            if (val != null && !val.isBlank()) {
                if (where.length() > 0) where.append(" AND ");
                where.append("CAST(\"").append(col).append("\" AS TEXT) ILIKE ?");
                vals.add("%" + val.trim() + "%");
            }
        }

        String sql = "SELECT * FROM \"" + s + "\".\"" + t + "\""
                + (where.length() == 0 ? "" : " WHERE " + where)
                + " LIMIT ? OFFSET ?";

        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = session.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int i = 1;
            for (String v : vals) ps.setString(i++, v);
            ps.setInt(i++, PAGE_SIZE);
            ps.setInt(i,   page * PAGE_SIZE);

            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                int n = meta.getColumnCount();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int c = 1; c <= n; c++) {
                        Object val = rs.getObject(c);
                        row.put(meta.getColumnName(c), val != null ? val.toString() : "");
                    }
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    public long fetchCount(ConnectionSession session, String schema, String table,
                           Map<String, String> filters) throws SQLException {
        String s = MetadataService.safe(schema);
        String t = MetadataService.safe(table);

        StringBuilder where = new StringBuilder();
        List<String> vals = new ArrayList<>();

        for (Map.Entry<String, String> e : filters.entrySet()) {
            String col = MetadataService.safe(e.getKey());
            String val = e.getValue();
            if (val != null && !val.isBlank()) {
                if (where.length() > 0) where.append(" AND ");
                where.append("CAST(\"").append(col).append("\" AS TEXT) ILIKE ?");
                vals.add("%" + val.trim() + "%");
            }
        }

        String sql = "SELECT COUNT(*) FROM \"" + s + "\".\"" + t + "\""
                + (where.length() == 0 ? "" : " WHERE " + where);

        try (Connection conn = session.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int i = 1;
            for (String v : vals) ps.setString(i++, v);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }
}