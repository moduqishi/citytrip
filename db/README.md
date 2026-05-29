# db 数据库脚本说明

本目录用于满足《JavaWeb编程》期末考核中“db 文件夹放置数据转储 SQL 脚本”的要求。

- `city_trip_db.sql`：当前项目的 MySQL 初始化脚本，包含数据库、用户、POI、行程、社区、行为事实表等建表语句，并内置成都 POI 演示数据。
- 后端开发使用的增量脚本仍保留在 `backend/sql/`，便于本地调试和结构检查。

推荐导入方式：

```powershell
mysql -u root -p < db/city_trip_db.sql
```

或进入 MySQL 后执行：

```sql
source db/city_trip_db.sql;
```
