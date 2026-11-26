-- Initial schema of the CustomerManagement database: the Customer table. Strings are nvarchar (Unicode);
-- the primary-key column is nvarchar(450), the other strings nvarchar(max).
CREATE TABLE [Customer] (
    [CustomerId] nvarchar(450) NOT NULL,
    [Name] nvarchar(max) NULL,
    [Address] nvarchar(max) NULL,
    [PostalCode] nvarchar(max) NULL,
    [City] nvarchar(max) NULL,
    [TelephoneNumber] nvarchar(max) NULL,
    [EmailAddress] nvarchar(max) NULL,
    CONSTRAINT [PK_Customer] PRIMARY KEY ([CustomerId])
);
