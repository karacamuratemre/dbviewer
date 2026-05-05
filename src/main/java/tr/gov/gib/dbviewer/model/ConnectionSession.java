package tr.gov.gib.dbviewer.model;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class ConnectionSession implements AutoCloseable {

    private HikariDataSource dataSource;
    private final String host;
    private final String database;
    private final String user;

    public ConnectionSession(String host, String port, String database,
                             String username, String password, boolean ssl) throws SQLException {
        this.host     = host;
        this.database = database;
        this.user     = username;

        String url = "jdbc:postgresql://" + host + ":" + port + "/" + database;
        if (ssl) url += "?ssl=true&sslmode=require";

        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(url);
        cfg.setUsername(username);
        cfg.setPassword(password);
        cfg.setMaximumPoolSize(3);
        cfg.setMinimumIdle(1);
        cfg.setConnectionTimeout(15_000);
        cfg.setValidationTimeout(5_000);
        cfg.setKeepaliveTime(30_000);
        cfg.setMaxLifetime(600_000);
        cfg.setIdleTimeout(300_000);
        cfg.setConnectionTestQuery("SELECT 1");

        try {
            dataSource = new HikariDataSource(cfg);
            try (Connection c = dataSource.getConnection()) {
                if (!c.isValid(5)) throw new SQLException("Sunucu yanıt vermedi.");
            }
        } catch (Exception e) {
            if (dataSource != null) { dataSource.close(); dataSource = null; }
            throw new SQLException(friendlyError(e.getMessage()), e);
        }
    }

    public Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed())
            throw new SQLException("Bağlantı yok.");
        return dataSource.getConnection();
    }

    public boolean isConnected() {
        return dataSource != null && !dataSource.isClosed();
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) dataSource.close();
    }

    public String getHost()     { return host; }
    public String getDatabase() { return database; }
    public String getUser()     { return user; }

    private String friendlyError(String msg) {
        if (msg == null) return "Bilinmeyen hata.";
        if (msg.contains("password"))                                    return "Kullanıcı adı veya şifre hatalı.";
        if (msg.contains("Connection refused"))                          return "Sunucuya ulaşılamadı. Adres veya port hatalı olabilir.";
        if (msg.contains("timeout") || msg.contains("timed out"))       return "Bağlantı zaman aşımına uğradı.";
        if (msg.contains("database") && msg.contains("does not exist")) return "Bu isimde bir veritabanı bulunamadı.";
        if (msg.contains("SSL") || msg.contains("ssl"))                 return "SSL hatası. SSL seçeneğini değiştirip tekrar deneyin.";
        if (msg.contains("FATAL"))                                       return "Erişim reddedildi: " + msg;
        return msg;
    }
}
