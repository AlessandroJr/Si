import re
from config import Config

try:
    import pymysql
    import pymysql.cursors
    _HAS_PYMYSQL = True
except ImportError:
    import MySQLdb
    import MySQLdb.cursors
    _HAS_PYMYSQL = False


def _tz_init_command():
    tz = (Config.MYSQL_TIMEZONE or "-05:00").strip()
    if re.fullmatch(r"[+-]\d{2}:\d{2}", tz):
        return f"SET time_zone = '{tz}'"
    return "SET time_zone = '-05:00'"


def get_connection():
    """Abre una conexión transaccional (autocommit=False) hacia MySQL."""
    kwargs = {
        "host": Config.MYSQL_HOST,
        "port": Config.MYSQL_PORT,
        "user": Config.MYSQL_USER,
        "charset": "utf8mb4",
        "autocommit": False,
    }
    init_cmd = _tz_init_command()
    if init_cmd:
        kwargs["init_command"] = init_cmd

    if _HAS_PYMYSQL:
        kwargs.update({
            "password": Config.MYSQL_PASSWORD,
            "database": Config.MYSQL_DATABASE,
            "cursorclass": pymysql.cursors.DictCursor,
            "connect_timeout": 10,
        })
        return pymysql.connect(**kwargs)

    kwargs.update({
        "passwd": Config.MYSQL_PASSWORD,
        "db": Config.MYSQL_DATABASE,
        "cursorclass": MySQLdb.cursors.DictCursor,
    })
    return MySQLdb.connect(**kwargs)
