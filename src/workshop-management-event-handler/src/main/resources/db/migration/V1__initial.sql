-- Initial schema of the WorkshopManagement read model.
--
-- Column types: string (key or foreign key) -> nvarchar(450), other string -> nvarchar(max),
--   UUID -> uniqueidentifier, LocalDateTime -> datetime2.
-- The foreign keys have no ON DELETE clause (= NO ACTION in SQL Server).
-- Vehicle.OwnerId is a plain column, not a foreign key.

CREATE TABLE [Customer] (
    [CustomerId] nvarchar(450) NOT NULL,
    [Name] nvarchar(max) NULL,
    [TelephoneNumber] nvarchar(max) NULL,
    CONSTRAINT [PK_Customer] PRIMARY KEY ([CustomerId])
);

CREATE TABLE [Vehicle] (
    [LicenseNumber] nvarchar(450) NOT NULL,
    [Brand] nvarchar(max) NULL,
    [OwnerId] nvarchar(max) NULL,
    [Type] nvarchar(max) NULL,
    CONSTRAINT [PK_Vehicle] PRIMARY KEY ([LicenseNumber])
);

CREATE TABLE [MaintenanceJob] (
    [Id] uniqueidentifier NOT NULL,
    [ActualEndTime] datetime2 NULL,
    [ActualStartTime] datetime2 NULL,
    [CustomerId] nvarchar(450) NULL,
    [Description] nvarchar(max) NULL,
    [EndTime] datetime2 NOT NULL,
    [Notes] nvarchar(max) NULL,
    [StartTime] datetime2 NOT NULL,
    [VehicleLicenseNumber] nvarchar(450) NULL,
    [WorkshopPlanningDate] datetime2 NOT NULL,
    CONSTRAINT [PK_MaintenanceJob] PRIMARY KEY ([Id]),
    CONSTRAINT [FK_MaintenanceJob_Customer_CustomerId] FOREIGN KEY ([CustomerId])
        REFERENCES [Customer] ([CustomerId]),
    CONSTRAINT [FK_MaintenanceJob_Vehicle_VehicleLicenseNumber] FOREIGN KEY ([VehicleLicenseNumber])
        REFERENCES [Vehicle] ([LicenseNumber])
);

CREATE INDEX [IX_MaintenanceJob_CustomerId] ON [MaintenanceJob] ([CustomerId]);

CREATE INDEX [IX_MaintenanceJob_VehicleLicenseNumber] ON [MaintenanceJob] ([VehicleLicenseNumber]);
