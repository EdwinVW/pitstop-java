-- Empties all Pitstop tables, without dropping the databases (the UI test uses this to start
-- from a clean slate).
-- Each statement is guarded with DB_ID(...), because a database only exists after its
-- service has started once.
--
-- Run it against the SQL Server container, e.g. from src/:
--   docker exec -i sqlserver /opt/mssql-tools18/bin/sqlcmd -S localhost -U sa \
--       -P '8jkGh47hnDw89H@q8LN2' -C -b -i /dev/stdin < scripts/clear-databases.sql

IF DB_ID('CustomerManagement') IS NOT NULL delete from CustomerManagement.dbo.Customer;

IF DB_ID('Invoicing') IS NOT NULL delete from Invoicing.dbo.Invoice;
IF DB_ID('Invoicing') IS NOT NULL delete from Invoicing.dbo.Customer;
IF DB_ID('Invoicing') IS NOT NULL delete from Invoicing.dbo.MaintenanceJob;

IF DB_ID('Notification') IS NOT NULL delete from Notification.dbo.Customer;
IF DB_ID('Notification') IS NOT NULL delete from Notification.dbo.MaintenanceJob;

IF DB_ID('VehicleManagement') IS NOT NULL delete from VehicleManagement.dbo.Vehicle;

IF DB_ID('WorkshopManagement') IS NOT NULL delete from WorkshopManagement.dbo.MaintenanceJob;
IF DB_ID('WorkshopManagement') IS NOT NULL delete from WorkshopManagement.dbo.Vehicle;
IF DB_ID('WorkshopManagement') IS NOT NULL delete from WorkshopManagement.dbo.Customer;

IF DB_ID('WorkshopManagementEventStore') IS NOT NULL delete from WorkshopManagementEventStore.dbo.WorkshopPlanningEvent;
IF DB_ID('WorkshopManagementEventStore') IS NOT NULL delete from WorkshopManagementEventStore.dbo.WorkshopPlanning;
