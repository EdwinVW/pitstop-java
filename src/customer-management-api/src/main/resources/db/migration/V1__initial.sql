-- Initial schema of the CustomerManagement database: the Customer table.
-- Names are unquoted, so PostgreSQL stores them in lowercase (customer, customerid); the JPA mapping uses
-- the same unquoted PascalCase names. The key column is varchar(450), the other strings text (no maximum).
CREATE TABLE Customer (
    CustomerId varchar(450) NOT NULL,
    Name text NULL,
    Address text NULL,
    PostalCode text NULL,
    City text NULL,
    TelephoneNumber text NULL,
    EmailAddress text NULL,
    CONSTRAINT PK_Customer PRIMARY KEY (CustomerId)
);
