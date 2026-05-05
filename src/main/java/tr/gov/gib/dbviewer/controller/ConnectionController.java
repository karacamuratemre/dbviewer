package tr.gov.gib.dbviewer.controller;

import tr.gov.gib.dbviewer.model.ConnectionSession;
import tr.gov.gib.dbviewer.service.MetadataService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.sql.SQLException;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ConnectionController {

    public static final String SESSION_KEY = "db_session";

    @Autowired
    private MetadataService metadataService;

    @PostMapping("/connect")
    public ResponseEntity<?> connect(@RequestBody Map<String, Object> body, HttpSession session) {
        String host     = str(body, "host");
        String port     = str(body, "port");
        String database = str(body, "database");
        String username = str(body, "username");
        String password = str(body, "password");
        boolean ssl     = Boolean.TRUE.equals(body.get("ssl"));

        if (host.isEmpty() || port.isEmpty() || database.isEmpty()
                || username.isEmpty() || password.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Tüm alanlar zorunludur."));
        }

        closeExisting(session);

        try {
            ConnectionSession cs = new ConnectionSession(host, port, database, username, password, ssl);
            session.setAttribute(SESSION_KEY, cs);
            session.setMaxInactiveInterval(1800);

            Map<String, String> result = new HashMap<>();
            result.put("host",     cs.getHost());
            result.put("database", cs.getDatabase());
            result.put("user",     cs.getUser());
            return ResponseEntity.ok(result);
        } catch (SQLException e) {
            return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(HttpSession session) {
        ConnectionSession cs = getSession(session);
        if (cs == null) return ResponseEntity.status(401).body(Map.of("error", "Oturum yok."));

        Map<String, String> result = new HashMap<>();
        result.put("host",     cs.getHost());
        result.put("database", cs.getDatabase());
        result.put("user",     cs.getUser());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/schemas")
    public ResponseEntity<?> schemas(HttpSession session) {
        ConnectionSession cs = getSession(session);
        if (cs == null) return ResponseEntity.status(401).body(Map.of("error", "Oturum yok."));
        try {
            List<String> schemas = metadataService.getSchemas(cs);
            return ResponseEntity.ok(schemas);
        } catch (SQLException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/schemas/{schema}/tables")
    public ResponseEntity<?> tables(@PathVariable String schema, HttpSession session) {
        ConnectionSession cs = getSession(session);
        if (cs == null) return ResponseEntity.status(401).body(Map.of("error", "Oturum yok."));
        try {
            List<String> tables = metadataService.getTables(cs, schema);
            return ResponseEntity.ok(tables);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/disconnect")
    public ResponseEntity<?> disconnect(HttpSession session) {
        closeExisting(session);
        session.invalidate();
        return ResponseEntity.ok(Map.of("ok", true));
    }

    public static ConnectionSession getSession(HttpSession session) {
        Object obj = session.getAttribute(SESSION_KEY);
        if (obj instanceof ConnectionSession) {
            ConnectionSession cs = (ConnectionSession) obj;
            if (cs.isConnected()) return cs;
        }
        return null;
    }

    private void closeExisting(HttpSession session) {
        Object obj = session.getAttribute(SESSION_KEY);
        if (obj instanceof ConnectionSession) {
            ConnectionSession cs = (ConnectionSession) obj;
            cs.close();
            session.removeAttribute(SESSION_KEY);
        }
    }

    private String str(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v != null ? v.toString().trim() : "";
    }
}