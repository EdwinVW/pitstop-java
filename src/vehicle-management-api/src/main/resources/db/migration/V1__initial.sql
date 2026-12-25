-- Initial schema of the VehicleManagement database: the Vehicle table.
-- Names are unquoted, so PostgreSQL stores them in lowercase (vehicle, licensenumber); the JPA mapping uses
-- the same unquoted PascalCase names. The key column is varchar(450), the other strings text (no maximum).
-- License numbers are stored in upper case (VehiclesController), because PostgreSQL compares case-sensitively.
CREATE TABLE Vehicle (
    LicenseNumber varchar(450) NOT NULL,
    Brand text NULL,
    Type text NULL,
    OwnerId text NULL,
    CONSTRAINT PK_Vehicle PRIMARY KEY (LicenseNumber)
);
