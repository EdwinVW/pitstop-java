-- Initial schema of the VehicleManagement database: the Vehicle table. Strings are nvarchar (Unicode);
-- the primary-key column is nvarchar(450), the other strings nvarchar(max).
CREATE TABLE [Vehicle] (
    [LicenseNumber] nvarchar(450) NOT NULL,
    [Brand] nvarchar(max) NULL,
    [Type] nvarchar(max) NULL,
    [OwnerId] nvarchar(max) NULL,
    CONSTRAINT [PK_Vehicle] PRIMARY KEY ([LicenseNumber])
);
