package pers.yufiria.craftorithm.database.loader;

import crypticlib.database.connection.ConnectionSource;
import pers.yufiria.craftorithm.config.DatabaseConfigs;

import java.sql.SQLException;

public enum PostgresqlDataSourceLoader implements DataSourceLoader {

    INSTANCE;

    @Override
    public ConnectionSource load() throws SQLException {
        //驱动由Paper按plugin.yml的libraries在运行时下载到插件类加载器,
        //这里显式加载驱动类, 保证它注册进DriverManager而不依赖线程上下文类加载器
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("PostgreSQL JDBC driver not found", e);
        }
        return PooledJdbcDataSourceLoader.load(DatabaseConfigs.POSTGRESQL.value(), "postgresql", 5432, "postgres");
    }

}