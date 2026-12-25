# Pitstop - Garage Management System
This repo contains a sample application based on a Garage Management System for Pitstop - a fictitious garage / car repair shop. 

> This is the Java version of the Pitstop Garage Management System. It was ported from the .NET implementation that can be found [here](https://github.com/edwinvw/pitstop).  

> All the **functional** information in the [Pitstop Wiki](https://github.com/edwinvw/pitstop/wiki) applies to the Java version as well. Technically there are some differences in the implementation details, but the core functionality is the same.

The primary goal of this sample is to demonstrate several software-architecture concepts like:  
* Microservices  
* CQRS  
* Event driven Architecture  
* Event sourcing  
* Domain Driven Design (DDD)  
* Eventual Consistency  

how to run the whole system locally with Docker (Docker Compose), and how to implement automated UI tests.

The application is built with Java 25, Spring Boot 4 and Maven.

See [src/README.md](src/README.md) for instructions on how to build, run and test the application using Docker Compose, and the [Arc42 architecture documentation](docs/arc42/arc42.md) in the `docs` folder for more information on the application's architecture.

![](pitstop-garage.png)

> This is an actual garage somewhere in Dresden Germany. Thanks to Thomas Moerkerken for the picture!
