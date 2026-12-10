package pers.yufiria.craftorithm.database.loader;

import crypticlib.database.connection.ConnectionSource;
import crypticlib.database.connection.PooledConnectionSource;
import org.bukkit.configuration.ConfigurationSection;

import java.sql.SQLException;

final class PooledJdbcDataSourceLoader {

    private PooledJdbcDataSourceLoader() {
    }

    static ConnectionSource load(
        ConfigurationSection config,
        String jdbcScheme,
        int defaultPort,
        String defaultUsername
    ) throws SQLException {
        String host = config.getString("host", "localhost");
        int port = config.getInt("port", defaultPort);
        String database = config.getString("database", "craftorithm");
        String params = config.getString("parameters");
        String username = config.getString("username", defaultUsername);
        String password = config.getString("password", "");
        String jdbcUrl = "jdbc:" + jdbcScheme + "://" + host + ":" + port + "/" + database;
        if (params != null && !params.isEmpty()) {
            jdbcUrl += "?" + params;
        }
        ConfigurationSection poolConfig = config.getConfigurationSection("pool");
        int maxConnections = poolConfig != null ? poolConfig.getInt("max_connections", 10) : 10;
        long maxIdleTimeMs = poolConfig != null ? poolConfig.getLong("max_idle_time_ms", 60000) : 60000;
        long maxLifetimeMs = poolConfig != null ? poolConfig.getLong("max_lifetime_ms", 1800000) : 1800000;
        long checkConnectionsEveryMs = poolConfig != null ? poolConfig.getLong("check_connections_every_ms", 5000) : 5000;
        boolean testBeforeGet = poolConfig != null && poolConfig.getBoolean("test_before_get", true);
        PooledConnectionSource connectionSource = new PooledConnectionSource(jdbcUrl, username, password);
        connectionSource.setMaxConnections(maxConnections);
        connectionSource.setMaxIdleTimeMs(maxIdleTimeMs);
        connectionSource.setMaxLifetimeMs(maxLifetimeMs);
        connectionSource.setCheckConnectionsEveryMs(checkConnectionsEveryMs);
        connectionSource.setTestBeforeGet(testBeforeGet);
        return connectionSource;
    }

}
