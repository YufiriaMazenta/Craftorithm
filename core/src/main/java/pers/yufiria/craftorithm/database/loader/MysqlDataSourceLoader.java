package pers.yufiria.craftorithm.database.loader;

import crypticlib.database.connection.ConnectionSource;
import pers.yufiria.craftorithm.config.DatabaseConfigs;

import java.sql.SQLException;

public enum MysqlDataSourceLoader implements DataSourceLoader {

    INSTANCE;

    @Override
    public ConnectionSource load() throws SQLException {
        return PooledJdbcDataSourceLoader.load(DatabaseConfigs.MYSQL.value(), "mysql", 3306, "root");
    }

}
