-- Initial schema of the WorkshopManagement read model.
--
-- Names are unquoted, so PostgreSQL stores them in lowercase (maintenancejob, vehiclelicensenumber); the JPA
-- mapping uses the same unquoted PascalCase names.
-- Column types: string (key or foreign key) -> varchar(450), other string -> text,
--   UUID -> uuid, LocalDateTime -> timestamp (without time zone: workshop wall-clock times).
-- The foreign keys have no ON DELETE clause (= NO ACTION).
-- Vehicle.OwnerId is a plain column, not a foreign key.

CREATE TABLE Customer (
    CustomerId varchar(450) NOT NULL,
    Name text NULL,
    TelephoneNumber text NULL,
    CONSTRAINT PK_Customer PRIMARY KEY (CustomerId)
);

CREATE TABLE Vehicle (
    LicenseNumber varchar(450) NOT NULL,
    Brand text NULL,
    OwnerId text NULL,
    Type text NULL,
    CONSTRAINT PK_Vehicle PRIMARY KEY (LicenseNumber)
);

CREATE TABLE MaintenanceJob (
    Id uuid NOT NULL,
    ActualEndTime timestamp NULL,
    ActualStartTime timestamp NULL,
    CustomerId varchar(450) NULL,
    Description text NULL,
    EndTime timestamp NOT NULL,
    Notes text NULL,
    StartTime timestamp NOT NULL,
    VehicleLicenseNumber varchar(450) NULL,
    WorkshopPlanningDate timestamp NOT NULL,
    CONSTRAINT PK_MaintenanceJob PRIMARY KEY (Id),
    CONSTRAINT FK_MaintenanceJob_Customer_CustomerId FOREIGN KEY (CustomerId)
        REFERENCES Customer (CustomerId),
    CONSTRAINT FK_MaintenanceJob_Vehicle_VehicleLicenseNumber FOREIGN KEY (VehicleLicenseNumber)
        REFERENCES Vehicle (LicenseNumber)
);

CREATE INDEX IX_MaintenanceJob_CustomerId ON MaintenanceJob (CustomerId);

CREATE INDEX IX_MaintenanceJob_VehicleLicenseNumber ON MaintenanceJob (VehicleLicenseNumber);
