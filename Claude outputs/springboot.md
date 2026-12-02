# CHAPTER 1 GETTING STARTED WITH SPRING BOOT 4.0

This chapter is the beginning of our practical learning and exploring of the newly released Spring Boot 4.0. In this fast-paced book, we will set up a complete Linux-based development environment, explore the key features that make Spring Boot 4.0 a significant release, and build our first working REST endpoint step by step. Every piece of code we write here connects to the next, forming the foundation of our project “Task Manager API” that we will carry and build upon through the subsequent chapters of this book.

### What is Spring Boot?

#### Core Philosophy of Spring Boot

The Spring Boot is an opinionated framework built on top of the Spring ecosystem that allows us to create production-ready Java applications with minimal configuration effort. At its core, it removes the need for developers to manually wire together extensive configuration files and dependency declarations. We get a framework that applies sensible defaults about how an application should be structured, while still giving us the freedom to override any of those defaults whenever our requirements call for something different.

The word opinionated is the key to understanding what Spring Boot does for us. It means the framework has made a set of deliberate decisions about how an application should be structured, which libraries it should use, and what sensible defaults look like. Rather than presenting a blank canvas that forces us to assemble every piece ourselves, the Spring Boot arrives with those pieces pre-assembled and pre-configured. A developer who adds the web starter immediately has a running HTTP server without writing a single configuration class. The framework decides that Tomcat is the embedded server, that Jackson handles JSON serialisation, and that port 8080 is the default. We accept those decisions unless we have a specific reason to override them.

The important counterpoint is that none of these opinions are forced on us permanently. Every default can be overridden through a property, a configuration class, or a replacement bean. If we prefer Undertow over Tomcat, we exclude the Tomcat starter and include the Undertow starter, and Spring Boot adapts without complaint. If we need a different port, a single line in **application.properties** is all it takes. This balance between sensible defaults and complete customisability is what makes Spring Boot productive for beginners and powerful for experienced engineers at the same time.

#### Architectural Changes in Spring Boot 4.0

With Spring Boot 4.0, the framework takes its most significant architectural step in several years. It now sits on top of Spring Framework 7.0, which requires Jakarta EE 11 as its foundation. This means that all enterprise-grade APIs we work with, from persistence to web servlets, now use the **jakarta.\*** namespace exclusively. The older **javax.\*** namespace is entirely absent, and Spring Boot 4.0 enforces that boundary cleanly without any backward compatibility layer whatsoever.

The shift to Spring Framework 7.0 and Jakarta EE 11 is more than a version number change. All the enterprise APIs that Java developers have relied on for years, from the Servlet API to the JPA annotations, now live under the **jakarta.\*** namespace rather than the older **javax.\*** namespace. For our Task Manager application, this means every import statement that previously read **javax.persistence.Entity** now reads **jakarta.persistence.Entity**. The Spring Boot 4.0 enforces this boundary firmly. There is no **javax.\*** compatibility shim is included, so any third-party library that has not migrated to the **jakarta.\*** namespace will not work with this version of the framework.

Within practical terms, the developers upgrading from Spring Boot 3.x will find that most changes are at the import level and that their application logic remains untouched. Libraries in the Spring ecosystem, including Spring Data JPA, Spring Security, and Spring Boot Actuator, have all been updated to target Jakarta EE 11. Third-party libraries that have not yet made this migration will need compatible alternatives or updated versions before they can be used with Spring Boot 4.0. We will see the jakarta.\* imports throughout the code we write in this book, starting with the JPA annotations in Chapter 3 and the validation annotations in Chapter 2.

#### Java 21 Baseline and Modern Language Features

Another foundational shift in this release concerns the baseline Java version. The Spring Boot 4.0 requires Java 21 as the minimum runtime, which opens several modern language features to us by default in every project we create. Records, sealed classes, and pattern matching for **switch** expressions are now standard tools in our development toolkit rather than experimental previews. We will take advantage of these features progressively as the chapters of this book advance, starting with records in this very chapter. Java 21 is the first long-term support release to include virtual threads, sealed classes, and record patterns all as stable features simultaneously. The Spring Boot 4.0 sets Java 21 as its hard minimum, which means we can use all three without any preview flags or experimental settings. Records are particularly relevant to our Task Manager project. In Chapter 1, we define the Task model as a record, which eliminates the boilerplate constructor, equals, **hashCode**, and **toString** methods that a traditional Java class would require. The compiler generates all of that automatically from the component list we declare.

Virtual threads, which we explore in depth in Chapter 4, are the Java 21 feature with the most direct impact on a Spring Boot REST API's performance characteristics. A traditional REST application is bounded by the number of OS threads the JVM can maintain comfortably, typically a few hundred to a low thousand. With virtual threads, that ceiling effectively disappears because virtual threads are scheduled by the JVM rather than the operating system and consume far less memory per thread. The Spring Boot 4.0 integrates virtual threads into Tomcat so that enabling them requires exactly one property rather than any code change. The combination of a modern language baseline and first-class virtual thread integration makes Spring Boot 4.0 a meaningful step forward for production REST APIs.

### Key Features of Spring Boot 4.0

Before we write our first line of code, it is worth spending a moment on the features that define Spring Boot 4.0 as a framework. Each of these features shapes how we design, build, and run our applications, and recognising them early will help us understand why our code looks the way it does as we progress. We will encounter each of them in practice across the chapters of this book.

#### Auto-configuration

One of the most powerful aspects of working with Spring Boot is its autoconfiguration mechanism. We add a dependency to our project, and the Spring Boot inspects the classpath at startup to determine which beans it should create and register automatically. We do not write XML configuration files or annotate dozens of classes to wire up an embedded web server, a database connection pool, or a security layer. The Spring Boot 4.0 finalises the move to **AutoConfiguration.imports** as the sole registration mechanism, removing the older **spring.factories** approach entirely from the framework.

The auto-configuration mechanism works through a conditional evaluation process that runs at application startup. The Spring Boot reads a registered list of auto-configuration classes from the **AutoConfiguration.imports** file, then evaluates each class against its **@Conditional** annotations. These annotations check the classpath, the currently registered beans, and the active properties to decide whether that auto-configuration should activate. The web autoconfiguration class activates only when spring-boot-starter-web is on the classpath and no custom **DispatcherServlet** bean has already been defined. This means that adding a dependency to **pom.xml** is often the only action required to enable a major framework capability.

Spring Boot 4.0 completes the migration of the auto-configuration registration mechanism from the older **spring.factories** file to the new **AutoConfiguration.imports** file. The practical effect for application developers is invisible, but it matters for library authors and anyone who reads the Spring Boot source code. The new mechanism is more type-safe and performs condition checks more efficiently at startup. For us as application developers, we declare a dependency, and the appropriate infrastructure appears in the running application context without any additional annotation or configuration class on our side.

#### Virtual Threads

The Spring Boot 4.0 brings first-class support for Project Loom's virtual threads, which became a stable Java feature in Java 21. We can enable virtual threads across our entire application's web layer with a single configuration property, **spring.threads.virtual.enabled=true**. Virtual threads allow our application to handle a dramatically larger number of concurrent connections without the overhead associated with traditional platform threads, and we achieve this without changing any of our controller or service code. The performance gain is most visible in I/O-bound workloads. The performance problem that virtual threads solve is rooted in how a traditional web server handles concurrent requests. Each incoming HTTP request is assigned to one OS platform thread for its entire lifetime. When that request waits on a database query, a network call, or a file read, the platform thread sits idle and blocked. The JVM can only maintain a few hundred to a few thousand platform threads before memory and context-switching overhead cause latency to degrade. Under heavy load, new requests queue behind the waiting ones even though most of those platform threads are doing nothing useful.

The virtual threads, introduced as a stable feature in Java 21 through Project Loom, solve this by decoupling the logical thread visible to application code from the underlying OS carrier thread. When a virtual thread blocks on I/O, the JVM parks it instantly and reassigns the carrier thread to another virtual thread that is ready to run. The carrier thread pool stays small, while the virtual thread pool is effectively unlimited. Our application code changes not at all because the virtual thread exposes the same Thread API that platform threads have always used. The Spring Boot 4.0 activates this capability for the entire web layer with one property, **spring.threads.virtual.enabled=true**, which we configure in Chapter 4.

#### Spring Boot Starters

Each starter is a curated dependency bundle that solves the version coordination problem for us. When we add **spring-boot-starter-web** to our **pom.xml**, the Spring Boot automatically brings in Spring MVC, an embedded Tomcat server, Jackson for JSON serialisation, and all their compatible transitive dependencies at the correct versions. We never need to hunt down compatible library versions manually or resolve conflicts between them. The Spring Boot 4.0 updates all its starters to align with Spring Framework 7.0 and Jakarta EE 11.

It is a single Maven or Gradle dependency that pulls in a curated set of libraries at mutually compatible versions. The spring-boot-starter-web starter, for example, brings in spring-webmvc, spring-context, tomcat-embed-core, jackson-databind, and all their transitive dependencies. We never specify version numbers for any of these because the spring-boot-starter-parent POM, which we declare as our project parent, manages a complete dependency BOM that covers hundreds of common Java libraries. The version numbers in that BOM have been tested together by the Spring team, which eliminates an entire category of version conflict bugs that plagued pre-Boot Spring projects.

The naming convention for starters follows **spring-boot-starter-{technology}** pattern. We will use **spring-boot-starter-data-jpa** in Chapter 3 to bring in Spring Data JPA and Hibernate, **spring-boot-starter-security** in Chapter 5 for Spring Security 7.0, **spring-boot-starter-actuator** in Chapter 4 for operational endpoints, and **spring-boot-starter-validation** in Chapter 2 for Jakarta Bean Validation support. Each of these starters follows the pattern of one dependency in **pom.xml,** and the corresponding auto-configuration activates automatically on the next startup.

#### GraalVM Native Image

The Spring Boot 4.0 continues to mature its native compilation support through **GraalVM**. We can compile a Spring Boot application into a native executable that starts in milliseconds and uses significantly less memory than a standard JVM deployment. It improves the ahead-of-time processing pipeline, which means that more of our application's beans and auto-configurations are correctly reflected in the native binary without requiring manual hint files. We will return to native compilation in Chapter 4, once our application has grown further.

A native image is a standalone executable compiled ahead of time from Java bytecode by the **GraalVM** Native Image compiler. Unlike a standard JVM application that interprets or JIT-compiles bytecode at runtime, a native image performs all compilation during the build process. The result is a binary that starts in single-digit milliseconds and uses a fraction of the memory that an equivalent JVM application requires. These characteristics make native images attractive for serverless functions, command-line tools, and microservices where cold-start latency and memory cost are directly linked to operational cost.

The challenge with native compilation is that Java reflection, dynamic class loading, and proxy generation are not fully visible to the ahead-of-time compiler unless they are explicitly declared in hint files. The Spring relies heavily on all three mechanisms for bean creation, auto-configuration, and repository proxy generation. The Spring Boot 4.0 improves its ahead-of-time processing pipeline so that the framework generates these hints automatically for most Spring beans and auto-configurations. We will revisit native compilation in Chapter 4 once the Task Manager API has grown to include persistence and security, at which point we can appreciate how the improved hint generation handles those more complex components.

#### Spring Boot Actuator

The Spring Boot Actuator ships as part of the framework and exposes a set of management endpoints that give us visibility into our running application. We can query the health status of our application, inspect its active configuration, view metrics on request rates and memory usage, and access detailed environment information, all through standard HTTP endpoints. These endpoints integrate with monitoring tools such as Prometheus and Grafana out of the box, making Actuator an indispensable part of any production Spring Boot deployment.

The actuator endpoints communicate over the same HTTP port as the application by default, though they can be moved to a separate management port in a production environment. Here, **/actuator/health** endpoint is the one that load balancers and container orchestration systems poll to decide whether to route traffic to an instance. When the database connection is lost or disk space drops below the configured threshold, the health endpoint returns DOWN and a well-configured load balancer stops sending requests to that instance immediately. This integration makes Actuator an essential part of any cloud-native Spring Boot deployment.

We will add the Actuator dependency in Chapter 4 and configure health, info, and metrics endpoints. The metrics endpoint is backed by Micrometer, which is a vendor-neutral measurement facade that can export data to Prometheus, Datadog, Graphite, and many other monitoring backends by switching a single dependency. The info endpoint returns application metadata that we declare in **application.properties** under the **info.\*** prefix, such as the application name, version, and description. These three endpoints together give us the observability foundation that any production REST API needs before it handles real traffic.

### Setting up Development Environment

Our development environment for this book runs entirely on Linux. We will set up three tools:

- JDK 21,

- IntelliJ IDEA Community Edition, and

- Apache Maven.

Each of these will be installed using SDKMAN!, a version manager that handles PATH configuration automatically and supports multiple installations side by side. This approach keeps our system-level configuration minimal and ensures that the same commands work across any major Linux distribution without needing root access for the Java and Maven steps.

![](figure:1)

##### Fig 1.1: Spring Boot 4.0 Architecture Stack

#### Installing JDK 21

We will make use of SDKMAN! to install and manage JDK 21 on our Linux machine. The SDKMAN! stores everything under our home directory, so no elevated privileges are needed for the Java installation itself. All subsequent Java and Maven installations in this setup will also go through SDKMAN!, such that it can give us a single, consistent foundation for our entire development environment. If you have used **nvm** for **Node.js** or **pyenv** for Python, then you will find SDKMAN! immediately familiar in both concept and usage. So, we will start by downloading and running the SDKMAN! installer

```java
curl -s "https://get.sdkman.io" | bash
```

This command downloads the official SDKMAN! installation script from the project website and pipes it directly into **bash** for execution. The script will create a **.sdkman** directory inside our home folder, add the necessary shell initialisation lines to our **.bashrc** file, and print a confirmation message when it finishes. We do not need to run it as root because everything installs inside our own user directory.

After the script completes, we will reload our shell environment to make the **sdk** command available in our current shell session:

```java
source "$HOME/.sdkman/bin/sdkman-init.sh"
```

This **source** command executes the SDKMAN! initialisation script in our current shell, which adds the **sdk** command to our PATH immediately. Without running this line, the shell would not recognise **sdk** until we close and reopen it. We only need this step once after the initial installation, because every new shell session will load SDKMAN! automatically through our shell profile from this point on.

We will now install the Eclipse Temurin distribution of JDK 21. The Temurin is the production-grade **OpenJDK** build maintained by the Eclipse Adoptium project and is the recommended runtime for Spring Boot applications:

```java
sdk install java 21.0.3-tem
```

After this command runs, the SDKMAN! will download the JDK 21 binaries, extract them into our **.sdkman/candidates/java/** directory, and automatically set **21.0.3-tem** as the active Java version for our shell session. The entire process takes between one and two minutes depending on network speed. Once it completes, we will verify the installation by checking the active Java version:

```java
java -version
```

The output will look similar to the following:

openjdk version "21.0.3" 2024-04-16 OpenJDK Runtime Environment Temurin-21.0.3+9 (build 21.0.3+9) OpenJDK 64-Bit Server VM Temurin-21.0.3+9 (build 21.0.3+9, mixed mode, sharing) The first line confirms the Java version number, and the second line identifies the Temurin build. As long as the version reads **21** or higher, our Java installation is complete. If the output shows a lower version, we can run:

```java
sdk use java 21.0.3-tem
```

to switch to the correct installation explicitly.

#### Installing IntelliJ IDEA Community Edition

We will now install IntelliJ IDEA Community Edition using Snap, as it manages the download, installation, and future updates automatically, which means we will always have the latest Community Edition release without any manual download or file management on our part.

```java
sudo snap install intellij-idea-community --classic
```

Here the **--classic** flag is required because IntelliJ IDEA needs access to our file system and other system resources that Snap's default strict confinement would otherwise block. After it finishes, we can launch IntelliJ IDEA from our application menu, or by typing **idea** in any new shell session and pressing Enter.

#### Installing Apache Maven

Next, we will install Apache Maven through SDKMAN!, following the same approach we used for JDK 21. This Maven is the build tool, which we will use throughout this book to compile our code, manage dependencies, and package our application into an executable JAR file.

So, we will install Maven with the following command:

```java
sdk install maven
```

Once the installation finishes, we can try to confirm that Maven is correctly linked to our JDK 21 installation:

```java
mvn -version
```

The output shall look similar to the following:

Apache Maven 3.9.6 (bc0240f3c744dd6b6ec2920b3cd08dcc6f4f8efa) Maven home: /root/.sdkman/candidates/maven/current Java version: 21.0.3, vendor: Eclipse Adoptium Java home: /root/.sdkman/candidates/java/21.0.3-tem The most important line here is **Java version**. It should reference version **21** and the Eclipse Adoptium vendor, confirming that Maven is correctly linked to the JDK we installed through SDKMAN!.

### Creating First Spring Boot Project

We will consider to use Spring Initializr to generate our first Task Manager project. The Spring Initializr is the official web-based project generator maintained by the Spring team, and it produces a fully configured Maven project with the correct Spring Boot parent POM, Java version settings, and our selected dependencies already declared.

#### Generating Project with Spring Initializr

To begin with, we will navigate to **start.spring.io**. We will then fill in the project settings using the table below. These settings establish the package naming convention, the runtime version, and the initial dependency set for the Task Manager application that we will develop and extend throughout every chapter of this book. If we match these values exactly, it will ensure that our project aligns with every code example that follows.

**Setting** Value **Project** Maven **Language** Java **Spring Boot** 4.0.x **Group** com.gitforgits **Artifact** taskmanager **Name** taskmanager **Packaging** Jar **Java** 21 **Dependenci** Spring Web, Spring Boot **es** DevTools After filling in these settings, we will click the Generate button at the bottom of the page.

```java
mkdir -p ~/projects
mv ~/Downloads/taskmanager.zip ~/projects/
cd ~/projects && unzip taskmanager.zip
cd taskmanager
```

The browser will download **taskmanager.zip** to our default downloads directory. We will then create a dedicated **~/projects** directory, move the archive there, extract it, and change into the newly created project folder.

#### Exploring Project Structure

After extracting the project, we will open it in IntelliJ IDEA and take a moment to understand the directory layout before writing any code. The Spring Initializr generates a consistent, opinionated project structure that we will encounter in every Spring Boot project we work with throughout this book. Following is the generated project:

![](figure:2)

The **/java** directory contains all our application source code, organised into packages under the base package com.gitforgits.taskmanager. The **/resources** directory holds configuration files and any static assets our application may serve. The **/java** directory is where we will write our test classes, a topic we address fully in Chapter 6. The pom.xml file at the project root declares our dependencies, the Spring Boot version, and the build configuration in one centralised place.

#### Understanding pom.xml file

We will open **pom.xml** and work through its key sections before writing any code. For developers who are new to Maven, this **pom.xml** file is the project's build descriptor which tells Maven what libraries the project depends on, which Java version to compile against, and what build plugins to use. And, the Spring Boot extends this with a parent POM that manages dependency versions centrally so that we never have to hunt for compatible version numbers ourselves.

Within the following, we will look at the parent declaration at the top of pom.xml first:

```java
<parent>
   <groupId>org.springframework.boot</groupId>
   <artifactId>spring-boot-starter-parent</artifactId>
   <version>4.0.0</version>
   <relativePath/>
</parent>
```

This **\<parent>** block makes **spring-boot-starter-parent** the parent of our project. That parent POM contains dependency management for hundreds of libraries at versions that are tested and guaranteed to work together. The immediate benefit is that we never need to specify a version number for any Spring Boot-managed dependency in our own **\<dependencies>** section. The **\<properties>** section comes next:

```java
<properties>
   <java.version>21</java.version>
</properties>
```

This single property tells both the Maven compiler plugin and the Spring Boot build infrastructure to target Java 21. If we were to change this value to **17** and try to compile code that uses Java 21 records, the build would fail at the compiler stage with an incompatible source version error.

Next, we then look at the **\<dependencies>** section:

```java
<dependencies>
   <dependency>
       <groupId>org.springframework.boot</groupId>
       <artifactId>spring-boot-starter-web</artifactId>
   </dependency>
   <dependency>
       <groupId>org.springframework.boot</groupId>
       <artifactId>spring-boot-devtools</artifactId>
       <scope>runtime</scope>
       <optional>true</optional>
   </dependency>
   <dependency>
       <groupId>org.springframework.boot</groupId>
       <artifactId>spring-boot-starter-test</artifactId>
       <scope>test</scope>
   </dependency>
</dependencies>
```

The first dependency, **spring-boot-starter-web**, is the starter that pulls in Spring MVC, embedded Tomcat server, Jackson for JSON serialisation, and all their transitive dependencies in one step.

The second dependency, **spring-boot-devtools**, adds development-time conveniences like automatic application restarts when our source files change, and we mark it **optional** so it is excluded when we package the application for production deployment.

And, the third dependency, **spring-boot-starter-test**, brings in **JUnit** 5, Mockito, and Spring Boot's testing utilities. Its **\<scope>test\</scope>** declaration means it is only available during test compilation and execution phases and will never appear inside our final application JAR. We will be relying on this starter in Chapter 6, but it is already present in our project from the moment Spring Initializr generated it.

### Building First REST Controller

We will now create the first working endpoint of our Task Manager API. So here, rather than connecting to a database immediately, we will start with a static list of tasks so that we can focus entirely on verifying the REST layer first. It will keep the scope of our first endpoint manageable and easy to follow for young develoeprs like you who are new to Spring Boot. In Chapter 3, we will replace this static list with a real database-backed repository.

#### Creating Task Model

We will represent a single task as a Java record. Now here, a record is a modern Java feature, available since Java 16 and now standard in Java 21, that lets us define an immutable data class with almost no boilerplate code. The Java generates the constructor, accessor methods, **equals**, **hashCode**, and **toString** implementations automatically from the component list we declare. In case, if you are familiar with traditional Java classes, then you will find these records as a significant reduction in typing while producing the same result.

So, we will create a new package named **model** under **taskmanager/** and add a file named **Task.java**:

```java
package com.gitforgits.taskmanager.model;
```

Now here, it is very important to remember for you, that every Java source file begins with a **package** declaration that tells the compiler which package this class belongs to. Our **Task** record lives in the **model** package, which is a naming convention that signals this class holds domain data.

We will now complete **Task.java** by adding the record declaration on the next line:

```java
package com.gitforgits.taskmanager.model;
public record Task(Long id, String title, String status) {
}
```

The **record** keyword followed by the component list **(Long id, String title, String status)** is all we need to define our task model. Java automatically creates a constructor that accepts all three components in order, and public accessor methods named **id()**, **title()**, and **status()**. We use **Long** for **id** rather than the primitive **long** because **Long** allows null values, which will matter later when Spring Data JPA assigns database-generated identifiers.

The two **String** fields hold the task's human-readable title and current status.

#### Creating Task Controller

We will now create the controller class that handles HTTP requests to our task endpoint. In Spring Boot, a controller is the component that sits between the client and our application logic. When a client sends an HTTP request, the Spring Boot's **DispatcherServlet** receives it, locates the correct controller method based on the request URL and HTTP method, invokes that method, and sends the return value back to the client as an HTTP response.

So, we will create a new package named **controller** under our base package and add a file named **TaskController.java**:

```java
package com.gitforgits.taskmanager.controller;
import com.gitforgits.taskmanager.model.Task;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
@RestController
@RequestMapping("/api/tasks")
public class TaskController {
```

Here,

- **@RestController** annotation combines two Spring annotations into one.

- **@Controller** part registers this class as a Spring-managed component that handles web requests.

- **@ResponseBody** part tells Spring that every method in this class should write its return value directly into the HTTP response body, rather than looking for a view template to render. And,

- The **@RequestMapping("/api/tasks")** annotation sets the base URL path for every endpoint we define inside this class.

Next, we will now add the endpoint method inside the class body:

```java
   @GetMapping
   public List<Task> getAllTasks() {
       return List.of(
           new Task(1L, "Set up development environment", "COMPLETED"),
           new Task(2L, "Build first REST endpoint",      "IN_PROGRESS"),
           new Task(3L, "Integrate Spring Data JPA",      "PENDING")
       );
   }
}
```

The **@GetMapping** annotation maps HTTP GET requests that arrive at **/api/tasks** to this method. We did not need to specify the path inside **@GetMapping** because the class-level **@RequestMapping** already established **/api/tasks** as the base path, and a **@GetMapping** without its own path inherits that mapping directly. The return type **List\<Task>** signals to Spring that this method returns a list of **Task** objects, and the framework will pass that list to the Jackson library for automatic JSON serialisation.

Within the method body, List.of() creates a fixed, unmodifiable list of three Task records. Each Task receives a Long literal for its id, followed by the title and status strings. We use the 1L notation for the first argument to explicitly create a Long value rather than an int. We deliberately hard-code these three tasks in this chapter because our goal is to confirm the REST layer functions correctly before introducing any persistence complexity. The Chapter 3 is going to replace this with actual database queries.

### Understanding @SpringBootApplication and Auto-configuration

#### @SpringBootApplication Annotation Overview

The entry point of our application is the **TaskmanagerApplication** class that Spring Initializr generated. We will open it and review the annotations it carries, because they explain a significant portion of what Spring Boot does automatically when our application starts.

![](figure:3)

So, we will open **TaskmanagerApplication.java** and take a closer look at its full contents:

```java
package com.gitforgits.taskmanager;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
@SpringBootApplication
public class TaskmanagerApplication {
    public static void main(String[] args) {
       SpringApplication.run(TaskmanagerApplication.class, args);
   }
}
```

In the above, the @SpringBootApplication annotation is a composed annotation, which means it combines three distinct Spring annotations into a single, convenient declaration:

- The first is **@Configuration**, which marks this class as a source of bean definitions.

- The second is **@EnableAutoConfiguration**, which instructs the Spring Boot to inspect our classpath at startup and apply all relevant autoconfiguration classes based on the libraries we have included. And,

- The third is **@ComponentScan**, which tells Spring to scan our base package and all its sub-packages for Spring-annotated classes such as **@RestController** and **@Service**.

The **main** method is the entry point that the JVM calls when we start our application. Inside it, the **SpringApplication.run()** receives two arguments:

- the class annotated with **@SpringBootApplication**, which establishes the base package for component scanning, and

- the **args** array from the command line.

The call to **run()** starts the entire Spring application context, boots the embedded Tomcat server, registers our **TaskController**, and prepares the application to accept HTTP requests.

#### How Auto-configuration Works at Runtime?

At this point, auto-configuration is doing a considerable amount of work on our behalf. The Spring Boot detected **spring-boot-starter-web** on the classpath and automatically configured an embedded Tomcat server, a **DispatcherServlet** to route incoming HTTP requests, and a Jackson **ObjectMapper** to serialise our **Task** records to JSON. We did not write a single line of configuration for any of these components. This convention-over-configuration principle is what makes Spring Boot especially productive for developers who are learning Java web development for the first time.

When the **TaskmanagerApplication.main** method calls **SpringApplication.run(),** the framework reads the **AutoConfiguration.imports** file bundled inside the spring-boot-autoconfigure JAR. That file lists hundreds of auto-configuration classes. The framework evaluates each one against its **@Conditional** annotations, checking the classpath, the existing beans, and the active properties. Because spring-boot-starter-web is on our classpath, the **EmbeddedWebServerFactoryCustomizerAutoConfiguration** condition evaluates to true, and Spring Boot creates and starts an embedded Tomcat server. The **DispatcherServletAutoConfiguration** condition also evaluates to true and registers a **DispatcherServlet** bound to the root path.

The Jackson auto-configuration detects that jackson-databind is on the classpath, because spring-boot-starter-web brings it in, and registers a Jackson **ObjectMapper** bean configured with sensible defaults for REST APIs. That **ObjectMapper** is the component that converts our **List\<Task>** return value into the JSON array the client receives. As we add more starters in subsequent chapters, additional auto-configurations will activate by exactly the same mechanism, and it progressively enriches the application context without requiring us to write configuration classes for standard infrastructure components.

### Running Application

#### Starting Application with Maven Wrapper

After all this, we can say that we are now ready to start the Task Manager API. For this, we can try the following from the root of our **taskmanager** directory:

```java
./mvnw spring-boot:run
```

This command triggers Maven's **spring-boot:run** goal, which compiles our source code, resolves all dependencies declared in **pom.xml**, and starts the application in the same JVM process.

After a few seconds, the output will show the Spring Boot startup banner followed by Tomcat log lines. We can look for these two lines in particular to confirm the application is ready:

Tomcat started on port 8080 (http) with context path '/' Started TaskmanagerApplication in 1.842 seconds (process running for 2.104) The startup time printed on the second line is something many of you remark on when encountering Spring Boot for the first time. Going from a single command to a live HTTP endpoint in under two seconds, with an embedded web server, dependency injection, and JSON serialisation all configured automatically, illustrates precisely why Spring Boot has become the dominant Java application framework.

#### Verifying Endpoint Response

After this, we can open a second shell window and send a GET request to verify our endpoint:

```java
curl -s http://localhost:8080/api/tasks | python3 -m json.tool
```

Here,

- the **-s** flag suppresses **curl**'s progress output. And,

- the **python3 -m json.tool** portion at the end pretty-prints the JSON response with proper indentation so it is easy to read directly in the output.

The response will be a JSON array containing our three hard-coded **Task** records:

\[ { "id": 1, "title": "Set up development environment", "status": "COMPLETED" }, { "id": 2, "title": "Build first REST endpoint", "status": "IN\_PROGRESS" }, { "id": 3, "title": "Integrate Spring Data JPA", "status": "PENDING" } \] This response confirms that our entire stack is working correctly. The HTTP request arrived at **DispatcherServlet**, which matched the URL **/api/tasks** to our **TaskController.getAllTasks()** method. The Spring Boot called the method, received our **List\<Task>**, passed it to the auto-configured Jackson **ObjectMapper**, which converted each record's components into JSON key-value pairs, and returned the final array as the HTTP response body. We built all of this with just two annotated Java files and zero configuration code. At this point, we have a fully operational Spring Boot 4.0 application running on Java 21. We were able to set up our development environment using SDKMAN!, generated a Maven project through Spring Initializr, understood each section of **pom.xml**, built our first REST controller by working through the annotations one by one, and verified the endpoint response with **curl**.

The Task Manager API we established here is the foundation for everything that follows. In the next chapter, we will add application properties, introduce YAML configuration, and see how Spring profiles enables us to target different deployment environments, simply from a single codebase.

# CHAPTER 2 CONFIGURATION AND PROFILES

Every real-world application needs more than a single hardcoded setup. A port number that works on a developer's laptop may conflict with another service in production. A log level that is useful during development floods a production log with noise. Connection credentials that are safe on a local machine must never travel to a public repository. The Spring Boot's configuration system solves all these problems with a layered, profile-aware mechanism that lets us change application behaviour without touching a single line of Java code.

Within this chapter we extend the Task Manager API we built in the previous chapter. We add a custom configuration class, bind it to a dedicated properties record, and then split the configuration into environment-specific profiles so that the application behaves differently on a developer workstation and in production. By the end, we will be able to see that the application reads its own settings from properties files, validates them at startup, and activates the correct profile through a single command-line flag.

### How Spring Boot Resolves Configuration?

#### Configuration Precedence Chain

Before writing a single property, it is worth understanding the order in which Spring Boot resolves configuration values. When the same key appears in more than one source, the source with the highest precedence wins. The Spring Boot 4.0 resolves configuration in the following order, from lowest to highest priority:

1. Default property values embedded inside auto-configuration classes.

2. **application.properties** or **application.yml** packaged inside the JAR.

![](figure:4)

**Fig 2.1: Configuration Precedence Order** 3. Profile-specific files such as **application-dev.properties** packaged inside the JAR.

4. Environment variables set in the operating system shell. 5. JVM system properties passed with the **-D** flag at startup. 6. Command-line arguments prefixed with **--**, such as **--server.port=9090**.

The command-line arguments therefore override everything else, which is exactly the behaviour we need when we want to override a setting for a single run without changing the file on disk. And, the environment variables occupy the second-highest slot, and also the right place to inject secrets such as database passwords in a container environment.

#### Practical Implications of Precedence

The most common confusion developers may encounter with Spring Boot configuration is a property that does not seem to take effect after they change its value in **application.properties**. The precedence chain explains why a higher-priority source is silently overriding the file-based value. The first step in diagnosing this is to check whether the same key is present as a JVM system property, passed with -D at startup, as an environment variable, or as a command-line argument. Any of these three sources will override the value in **application.properties**, because all three sit above the file sources in the precedence chain.

However, there is a practical diagnostic technique available, which is to query **/actuator/env** endpoint, which we will learn to configure in Chapter 4. That endpoint returns a JSON object showing every active property and the source it came from. There, we can look up a specific key and immediately see whether it is coming from our **application.properties** file or from an environment variable that a CI pipeline or container orchestration system injected. It makes the configuration precedence chain not just a theoretical concept but a directly observable fact we can inspect at runtime whenever something does not behave as expected.

### Working with application.properties

#### Server and Application Settings

The Spring Boot reads **/resources/application.properties** automatically. Here, we do not need to register it anywhere. We just open the file that Spring Initializr created and replace its content with the following.

```java
spring.application.name=taskmanager
server.port=8080
server.compression.enabled=true
server.compression.mime-types=application/json,text/html
taskmanager.api-version=v1
taskmanager.max-tasks=100
taskmanager.default-status=PENDING
```

Here, we set **spring.application.name** to taskmanager. The Spring Boot uses this value when it registers the application with service-discovery tools and when it prefixes log output. The name appears in the startup banner so we can confirm at a glance which application is running.

The **server.port** property tells the embedded Tomcat server which TCP port to listen on. The default is already 8080, so this line is redundant at the moment, but stating it explicitly makes the configuration self-documenting and easy to override later.

The two **server.compression.\*** properties instruct Tomcat to compress HTTP responses. The first enables compression, and the second restricts it to the two MIME types (one is the **application/json** for our REST responses and the other is **text/html** for any HTML pages the application might serve in the future).

#### Custom Application-specific Properties

The three **taskmanager.\*** properties are entirely our own invention. The Spring Boot does not know what they mean yet. I will be teaching it in the next section by binding them to a typed Java record.

The three **taskmanager.\*** properties we declare in **application.properties** have no built-in meaning to Spring Boot. The framework does not know what **taskmanager.api**-version or **taskmanager.max-tasks** represent. At this stage they are raw strings that we could read with **@Value** annotations, but that approach is fragile because a typo in the key name compiles without error and fails only at runtime. The right solution, which we implement in the next section, is to bind the entire prefix to a strongly typed Java record using **@ConfigurationProperties.**

The naming convention for custom properties should follow the same relaxed-binding rules that Spring Boot applies to all its own propertiesm, which is lowercase words separated by hyphens, such as **taskmanager.apiversion** and **taskmanager.max-tasks**. This kebab-case format is the canonical form. The Spring Boot's relaxed binding will automatically match it to **camelCase** field names, **apiVersion** and **maxTasks**, in our configuration record, so we do not need to name the record components with hyphens.

### Binding Custom Properties with @ConfigurationProperties

When properties are referenced by their string keys using @Value("${taskmanager.api-version}") is fragile. A typo in the key compiles without error and fails only at runtime. The Spring Boot's **@ConfigurationProperties** mechanism binds an entire prefix of properties to a Java record at startup, validates the types, and makes the values available as strongly typed fields.

#### Creating Properties Record

We will create a file **TaskManagerProperties.java** inside **/taskmanager/config/**and add the following code:

```java
package com.gitforgits.taskmanager.config;
import org.springframework.boot.context.properties.ConfigurationProperties;
@ConfigurationProperties(prefix = "taskmanager")
public record TaskManagerProperties(
       String apiVersion,
       int maxTasks,
       String defaultStatus) {
}
```

In the above script, the **@ConfigurationProperties(prefix = "taskmanager")** annotation tells Spring Boot to scan all properties whose keys begin with taskmanager. and bind them to the record's components. The binding is relaxed, meaning that taskmanager.api-version in the properties file maps to the apiVersion component in the record (kebab-case to camelCase conversion happens automatically). The maxTasks component is an int, so Spring Boot converts the string "100" from the file to the integer 100 before injection. If the conversion fails because the value is not a valid integer, the application refuses to start and prints a clear error message. The record keyword produces an immutable data carrier. Once Spring Boot populates the record at startup, its values cannot change, which is the correct semantic for configuration.

#### Enabling Properties Record

Here, the **@ConfigurationProperties** record must be registered with the application context.

So to do this, we will open **TaskmanagerApplication.java** and update it as follows.

```java
package com.gitforgits.taskmanager;
import com.gitforgits.taskmanager.config.TaskManagerProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
@SpringBootApplication
@EnableConfigurationProperties(TaskManagerProperties.class)
```

Within the above, the Spring Boot will read the taskmanager.\* properties from **application.properties**, bind them to the record's components, and make the record available for injection anywhere in the application.

![](figure:5)

##### Fig 2.2: @ConfigurationProperties Binding Flow

#### Injecting Properties Record into Controller

With the record now a bean, we can inject it into the controller using constructor injection. To do this, we access the **TaskController.java** and replace its content with:

```java
package com.gitforgits.taskmanager.controller;
import com.gitforgits.taskmanager.config.TaskManagerProperties;
import com.gitforgits.taskmanager.model.Task;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.Map;
@RequestMapping("/api/tasks")
public class TaskController {
   private final TaskManagerProperties properties;
   public TaskController(TaskManagerProperties properties) {
       this.properties = properties;
   }
   @GetMapping
   public List<Task> getAllTasks() {
       return List.of(
           new Task(1L, "Set up development environment", "COMPLETED"),
           new Task(2L, "Build first REST endpoint",      "IN_PROGRESS"),
           new Task(3L, "Integrate Spring Data JPA",      properties.defaultStatus())
       );
   }
   @GetMapping("/info")
   public Map<String, String> getApiInfo() {
       return Map.of(
           "version",  properties.apiVersion(),
           "maxTasks", String.valueOf(properties.maxTasks())
       );
   }
}
```

After this, the constructor declares a single parameter of type **TaskManagerProperties**. The Spring Boot's dependency injection engine sees the parameter, finds the **TaskManagerProperties** bean in the context (the one registered by **@EnableConfigurationProperties**), and passes it in when the controller is instantiated. The **private final** field stores the reference.

The **getAllTasks** method now reads the default status for the third task from the properties record instead of hardcoding the string **"PENDING"**. If we change **taskmanager.default-status** in the properties file, the third task's status changes without touching the controller.

The **getApiInfo** method is a new endpoint mapped to **GET /api/tasks/info**. It returns a JSON object with the API version and the maximum task count. The **Map.of()** factory creates an immutable two-entry map, and Jackson serialises it to **{"version":"v1","maxTasks":"100"}**. This endpoint gives API consumers a lightweight way to confirm which version of the service they are talking to.

Once we run the application:

```java
./mvnw spring-boot:run
```

It will display:

**.   \_\_\_\_          \_            \_\_ \_ \_ /\\\\ / \_\_\_'\_ \_\_ \_ \_(\_)\_ \_\_  \_\_ \_ \\ \\ \\ \\ ( ( )\\\_\_\_ | '\_ | '\_| | '\_ \\/ \_\` | \\ \\ \\ \\ \\\\/  \_\_\_)| |\_)| | | | | || (\_| |  ) ) ) ) '  |\_\_\_\_| .\_\_|\_| |\_|\_| |\_\\\_\_, | / / / / =========|\_|==============|\_\_\_/=/\_/\_/\_/ :: Spring Boot ::                (v4.0.0)**

**...**

taskmanager started on port 8080 After this, we will open a second shell tab and query the new info endpoint.

```java
curl http://localhost:8080/api/tasks/info
{"version":"v1","maxTasks":"100"}
```

The values come directly from the properties file through the **TaskManagerProperties** record. And, we can say that we now have a clean separation between configuration data and application logic.

### YAML Configuration as Alternative

#### Translating Properties to YAML

Some developer teams prefer YAML over the properties format. And, it is because the YAML's indentation makes hierarchical keys visually cleaner. However, the Spring Boot supports both formats with identical semantics. So here, the entire **application.properties** file we wrote translates to the following YAML:

```java
spring:
 application:
   name: taskmanager
server:
  port: 8080
 compression:
   enabled: true
   mime-types: application/json,text/html
taskmanager:
  api-version: v1
  max-tasks: 100
  default-status: PENDING
```

The YAML uses indented blocks to express the same dot-separated hierarchy that properties files express with dots. The **server.compression.enabled** key becomes three indented levels, including server, compression, and enabled. The values are identical, only the syntax differs.

#### Avoiding Mixed Configuration Formats

I wil never suggest to create the **.yml** file alongside the **.properties** file for the same base name. Because, the Spring Boot will load both and merge them, which can produce confusing results. I will always recommend to pick one format per application and remain consistent. A developer who migrates from one format to the other and forgets to delete the original file will end up with an application that reads values from both sources, and the merge behaviour is not always obvious without consulting the documentation. The simplest rule is to pick one format for the entire project and never mix them. If the project starts with **application.properties**, every environment-specific file should also use .properties. If the team decides to migrate to YAML, the migration should cover all configuration files in a single commit and the old .properties files should be deleted in the same commit. It will keep the configuration source of truth unambiguous and prevents a scenario where a property change in one file appears to have no effect because the other file is silently supplying the old value.

### Spring Profiles

A Spring profile is a named set of configuration values that the application activates on demand. When the **dev** profile is active, the Spring Boot loads **application.properties** first and then overlays it with **application-dev.properties**. The properties defined in the profile-specific file override their counterparts in the base file; properties absent from the profile-specific file keep their base values. This overlay model means profile files only need to contain the properties that differ from the defaults.

![](figure:6)

##### Fig 2.3: Spring Profile Activation Flow

#### Creating Development Profile

We will create a new file **application-dev.properties** inside **resources/**.

```java
server.port=8080
logging.level.com.gitforgits=DEBUG
spring.devtools.restart.enabled=true
```

The **server.port=8080** line is the same as the base file. We repeat it here explicitly so the dev profile is self-documenting, such that anyone reading the file knows at a glance which port the application uses in development. The **logging.level.com.gitforgits=DEBUG** property sets the log level for every class inside the **com.gitforgits** package hierarchy to **DEBUG**. And, the **spring.devtools.restart.enabled=true** property activates **DevTools** automatic restarts. When we change a **.class** file (which happens automatically when we save a source file in an IDE with incremental compilation), the **DevTools** detects the change and restarts the application context within one or two seconds. This is far faster than a full JVM restart, which is the default behaviour without **DevTools**.

#### Creating Production Profile

Next, we then create a second file named **application-prod.properties** in the same directory:

```java
server.port=9090
logging.level.com.gitforgits=WARN
spring.devtools.restart.enabled=false
```

Here, the production profile runs on port 9090 so it does not conflict with port 8080 if both profiles are deployed on the same host during a blue-green deployment. The log level drops to **WARN**, which means only warnings and errors appear in the production log; informational and debug messages are suppressed to reduce log volume and storage costs.

#### Activating Profile

We can activate a profile by passing the **--spring.profiles.active** argument on the command line. The Spring Boot reads this argument, finds the corresponding profile-specific properties file, and overlays it on the base file.

To start the application with the development profile:

```java
./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=dev
```

The startup log confirms which profile is active.

```java
The following 1 profile is active: "dev"
```

To start with the production profile:

```java
./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=prod

The following 1 profile is active: "prod"
```

When the production profile is active, the application binds to port 9090. We can verify it by querying the info endpoint on the new port.

```java
curl http://localhost:9090/api/tasks/info
{"version":"v1","maxTasks":"100"}
```

Here, the response is identical because **taskmanager.\*** properties are defined only in the base file and both profiles inherit them. If we wanted a different API version in production, we would add **taskmanager.api-version=v2** to **application-prod.properties** and it would override the base value for the duration of that profile activation.

### Overriding Individual Properties at Runtime

#### Command-Line Argument Override

The profiles manage groups of related settings, but sometimes we need to override just one property for a single run without creating a new profile. The command-line arguments handle this case cleanly.

```java
./mvnw spring-boot:run \
  -Dspring-boot.run.arguments="--spring.profiles.active=dev --server.port=8090"
```

The **--server.port=8090** argument overrides the server.port value from both the base file and the active profile file because command-line arguments sit at the top of the precedence chain. The development profile's logging and DevTools settings remain in effect, and only the port changes.

#### Runtime Overrides Scenarios

This override technique is useful when running two instances of the same application side by side on a single machine for manual testing.

The most common scenario for command-line overrides is running two instances of the same application side by side on a single development machine. Both instances share the same **application.properties**, which specifies port 8080. We can start the second instance on a different port without creating a new profile or modifying any file. This is particularly useful when testing how two versions of the same service interact before committing to a deployment.

### Validating Configuration at Startup

As the **TaskManagerProperties** record builds up, some of the properties become mandatory and others must satisfy constraints. For example, the **maxTasks** should never be zero or negative because an API that refuses all tasks is not functional. The Spring Boot integrates with Jakarta Bean Validation to enforce these constraints at startup.

#### Adding Validation Starter

We will now add the validation starter to **pom.xml**. For this, inside the **\<dependencies>** block, we add the following:

```java
<dependency>
   <groupId>org.springframework.boot</groupId>
   <artifactId>spring-boot-starter-validation</artifactId>
</dependency>
```

#### Applying Validation Constraints to Record

Next, we then update **TaskManagerProperties.java** to add validation annotations.

```java
package com.gitforgits.taskmanager.config;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
@ConfigurationProperties(prefix = "taskmanager")
@Validated
public record TaskManagerProperties(
       @NotBlank String apiVersion,
       @Min(1)   int maxTasks,
       @NotBlank String defaultStatus) {
}
```

Here, the **@Validated** annotation on the record tells Spring Boot to run Jakarta Bean Validation after binding the properties. The **@NotBlank** constraint on **apiVersion** and **defaultStatus** ensures those strings are neither null nor empty. The **@Min(1)** constraint on **maxTasks** ensures the value is at least 1.

#### Observing Validation Failure

Now, to observe validation in action, we will temporarily set **taskmanager.maxtasks=0** in **application.properties** and start the application.

```java
./mvnw spring-boot:run
```

It will produce the output as:

\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\* APPLICATION FAILED TO START \*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*

Description:

Binding to target com.gitforgits.taskmanager.config.TaskManagerProperties failed:

Property: taskmanager.maxTasks Value: "0" Reason: must be greater than or equal to 1 Here, actually the Spring Boot refuses to start and prints the property name, its invalid value, and the violated constraint. This is the configuration validation feedback loop that saves hours of debugging, like an invalid configuration produces an immediate, readable error at startup rather than a mysterious failure at runtime when the first request arrives.

So now, after all the changes in this chapter, the project tree looks something like this:

![](figure:7)

This chapter built the configuration layer of the Task Manager API. We explored Spring Boot's six-level configuration precedence chain, which determines which value wins when the same key appears in multiple sources. We populated **application.properties** with server settings and custom **taskmanager.\*** properties. We bound those custom properties to the **TaskManagerProperties** record using **@ConfigurationProperties**, which gives us type safety, relaxed binding, and startup-time validation. We updated **TaskController** to inject the record through its constructor and to expose a new **/api/tasks/info** endpoint that returns the version and capacity metadata. We added Jakarta Bean Validation constraints to ensure the application refuses to start with missing or out-of-range configuration values. Finally, we created **application-dev.properties** and **application-prod.properties** and activated each profile through command-line arguments and environment variables. The application now has a firm, testable configuration foundation. In the next chapter, we will replace the in-memory task list with a real database, introduce Spring Data JPA, H2 in-memory database, and **PostgreSQL.** The profile infrastructure we built in this chapter will carry that database-specific configuration cleanly.

# CHAPTER 3 DATA ACCESS WITH SPRING DATA JPA

The Task Manager API currently holds its data in an in-memory list inside the controller. Every time the application restarts, the list resets to its hardcoded three items. A real application stores data persistently in a relational database and retrieves it on demand. In this chapter we connect the Task Manager API to a database, define a JPA entity, write a repository, and query data using nothing more than a Java interface.

We will use the H2 in-memory database during development. H2 starts automatically with the application, requires no installation, and discards all data when the application stops. For production, we will configure **PostgreSQL** using the profile system we built in Chapter 2. The profile-aware datasource configuration means we flip a single command-line flag to switch between the two databases.             

By the end of the chapter, the Task Manager API can store tasks in a database, can retrieve all of them through a repository method, and can expose the same REST endpoints as before.

### Adding Dependencies

#### Spring Data JPA Starter

We will add the two dependencies inside the **\<dependencies>** block in **pom.xml**:

```java
<dependency>
   <groupId>org.springframework.boot</groupId>
   <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>
<dependency>
   <groupId>com.h2database</groupId>
   <artifactId>h2</artifactId>
   <scope>runtime</scope>
</dependency>
```

Here, the **spring-boot-starter-data-jpa** starter pulls in Spring Data JPA, the Hibernate ORM (Object-Relational Mapper), and the Jakarta Persistence API.

Together, these three libraries handle the translation between Java objects and database rows. We can write plain Java classes annotated with JPA annotations. And, the Hibernate can translate those annotations into SQL **CREATE TABLE**, **INSERT**, **SELECT**, and can also **UPDATE** statements at runtime.

#### H2 In-Memory Database Driver

The **h2** dependency adds the H2 database driver. The **\<scope>runtime\</scope>** declaration tells Maven that the H2 JAR is needed when the application runs but not when it compiles. It is a pure-Java relational database engine that runs entirely inside the JVM process. It does not require a separate database server, a network connection, or any installation on the developer's machine. When the application starts, the H2 creates its tables in memory, accepts SQL queries over a JDBC connection just as any other relational database would, and discards all data when the JVM shuts down.

This H2 also includes a browser-based administration console that we enable in this chapter via the property **spring.h2.console.enabled=true**. The console is also accessible at **http://localhost:8080/h2-console** while the application runs and provides a SQL editor where we can inspect table contents, run ad-hoc queries, and verify that the **DataInitializer** seeded the expected rows. This console actually replaces the need for an external database administration tool during development and is one of the features that makes the development feedback loop with H2 particularly fast and frictionless compared to working against a remote database instance.

### Understanding JPA Layers

The following figure 3.1 demonstrates how the layers connect:

![](figure:8)

##### Fig 3.1: Spring Data JPA Request Flow

Here, a REST request enters the system at the controller, which delegates data retrieval to a repository. The repository is a Spring Data interface, and the Spring Boot generates a concrete implementation at startup. That generated implementation uses Hibernate to translate method calls into SQL queries. The Hibernate sends those queries to the database driver, which communicates with the actual database. The result travels back up the same chain, where the database rows become Java objects, the Java objects become JSON, and the JSON leaves as the HTTP response.

This chain is important to understand because it tells us exactly where to look when something goes wrong. A malformed JSON request is a controller problem. A missing record is a repository or query problem. A connection failure is a datasource configuration problem. Each layer has a clear, narrow responsibility.

### Converting Task to JPA Entity

#### Records not as JPA Entities

Within Chapter 1, we already defined Task as a Java record. The Hibernate needs to instantiate an empty object first and then populate each field as it reads a database row. We therefore convert Task from a record to a standard JPA entity class.

The JPA specification imposes a specific contract on entity classes that Java records fundamentally cannot satisfy. The first requirement is a public or protected no-argument constructor. The Hibernate needs the no-argument constructor to instantiate an empty object before populating each field from a database row. Without it, the Hibernate cannot reconstruct a Task from the result set returned by a SELECT query.

The second requirement is that fields must be mutable. The records are immutable by design, as every component is declared final and there are no setter methods. The Hibernate needs to call setter methods, or write directly to fields via reflection, after instantiating the empty object from the result set. An immutable record gives Hibernate no mechanism to do this. These two incompatibilities mean we must convert Task from a record to a standard class with a no-argument constructor, private fields, and explicit getter and setter methods. We make this conversion at the start of this chapter, replacing the three-component record with a full JPA entity class annotated with **@Entity, @Id,** and **@GeneratedValue.**

#### Revised Task Entity Class

Now here, we will replace the content of **Task.java** with the following.

```java
package com.gitforgits.taskmanager.model;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
@Entity
@Table(name = "tasks")
public class Task {
   @Id
   @GeneratedValue(strategy = GenerationType.IDENTITY)
   private Long id;
   private String title;
   private String status;
   public Task() {}
    public Task(String title, String status) {
       this.title  = title;
       this.status = status;
   }
   public Long   getId()     { return id; }
   public String getTitle()  { return title; }
    public String getStatus() { return status; }
   public void setTitle(String title)   { this.title  = title; }
    public void setStatus(String status) { this.status = status; }
}
```

After replacing, the **@Entity** annotation marks the class as a JPA entity. The Hibernate scans for all classes carrying this annotation at startup and maps each one to a database table. The **@Table(name = "tasks")** annotation specifies the exact table name.

Without it, the Hibernate would derive the table name from the class name, which works for simple names but can surprise us when class names do not map neatly to plural table naming conventions. The **@Id** annotation on the **id** field designates it as the primary key of the **tasks** table. Every JPA entity must have exactly one **@Id** field. The **@GeneratedValue(strategy = GenerationType.IDENTITY)** annotation instructs Hibernate to delegate primary key generation to the database's auto-increment mechanism. When we insert a new row without supplying an **id**, the database assigns one and Hibernate reads it back and populates the field on the returned object automatically.

The no-argument constructor **public Task() {}** satisfies the JPA specification. The Hibernate uses it to create an empty **Task** object before populating each field from the result set. The two-argument constructor **public Task(String title, String status)** is our own convenience constructor for creating tasks in application code without supplying an **id**, because the database will generate that value on insert. The **id** parameter is intentionally absent from this constructor.

The getter methods follow the standard **JavaBean** naming convention. The Jackson reads them when serialising a **Task** object to JSON. The setter methods allow Hibernate to populate the fields after it instantiates the empty object using the no-argument constructor. Without the setters, the Hibernate would have no way to write the column values into the object.

### Creating TaskRepository

#### Declaring Repository Interface

The Spring Data JPA generates a fully functional data-access layer from a single interface declaration. We can create that interface in a new **repository** package inside the project.

For this, we will create the file **TaskRepository.java**:

```java
package com.gitforgits.taskmanager.repository;
import com.gitforgits.taskmanager.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface TaskRepository extends JpaRepository<Task, Long> {
   List<Task> findByStatus(String status);
}
```

From the above, the interface extends **JpaRepository\<Task, Long>**. The first generic parameter, **Task**, tells Spring Data which entity this repository manages. The second parameter, **Long**, is the type of that entity's primary key. From these two pieces of information, the Spring Data generates a concrete implementation class at startup and registers it as a Spring bean in the application context.

#### Auto-Generated CRUD Methods

The generated implementation includes over a dozen ready-to-use methods without any code from us. The **save** method persists or updates a task, the **findById** method retrieves a task by its primary key, the **findAll** method returns every task as a **List\<Task>**, the **count** method returns the total number of rows, and the **deleteById** method removes a task by its primary key. We gain all of these without writing a single SQL statement or implementation class. The Spring Data generated implementation provides a complete set of data-access operations without any code from us. We can call **taskRepository.save(task)** to either insert a new row or update an existing one, with the distinction determined automatically by whether the entity id field is null. The **taskRepository.findById(id)** method returns an **Optional\<Task>** that is empty when no row with that primary key exists, which we use in Chapter 4 when implementing the GET **/api/tasks/{id}** endpoint. The **taskRepository.findAll()** method issues a SELECT \* FROM tasks query and maps every row to a Task object. The **taskRepository.deleteById(id)** method issues a DELETE FROM tasks WHERE **id = ?** statement.

The **count()** method returns the total number of rows as a long, and we rely on it in the **DataInitializer** to guard against inserting duplicate seed data on every restart. All of these operations are transactional by default when the spring-boot-starter-data-jpa starter is on the classpath, meaning that each call runs inside its own transaction that commits on success and rolls back on any unchecked exception. We never write a try-catch block, a commit call, or a rollback call for any of these operations. The Spring Data and Spring transaction management handle that contract transparently, and allows us to focus on the application logic rather than the database protocol.

#### Custom Derived Query Methods

The **findByStatus** method is a derived query method. The **findByStatus** method we declare in **TaskRepository** is called a derived query method because Spring Data derives the SQL from the method name itself.

The method name **findByStatus** breaks into three tokens:

- Find,

- By, and

- Status.

The Spring Data reads find as SELECT, By as WHERE, and Status as the column name. The single method parameter provides the bind value for the WHERE clause. The Spring Data assembles these tokens into SELECT \* FROM tasks WHERE **status = ?** and binds the status argument at query time. We do not write this SQL anywhere; the entire translation happens automatically when the application context starts.

The derived query mechanism covers a wide vocabulary that extends well beyond simple equality checks. A method named **findByStatusAndTitle** generates a two-column WHERE clause with two bind parameters. A method named **findByStatusOrderByTitleAsc** appends an ORDER BY title ASC clause. A method named **countByStatus** returns a Long rather than a list, generating SELECT COUNT(\*) FROM tasks WHERE **status = ?**. A method named **existsByTitle** returns a boolean using an existence check query. For the Task Manager API, **findByStatus** is sufficient for our current needs, but knowing the broader vocabulary prepares us for more complex filtering requirements as the application evolves.

### Seeding Initial Data

#### DataInitializer Component

The H2 database starts empty every time the application launches because H2 holds its data in memory and discards it on shutdown. To check if the **GET /api/tasks** endpoint returns meaningful data during development, we will add a **DataInitializer** component that inserts three starter tasks when the application starts and the table is empty.

So here, we will create the file **DataInitializer.java** in a new **init** package.

```java
package com.gitforgits.taskmanager.init;
import com.gitforgits.taskmanager.model.Task;
import com.gitforgits.taskmanager.repository.TaskRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
@Component
public class DataInitializer implements CommandLineRunner {
   private final TaskRepository taskRepository;
   public DataInitializer(TaskRepository taskRepository) {
       this.taskRepository = taskRepository;
   }
   @Override
   public void run(String... args) {
       if (taskRepository.count() == 0) {
           taskRepository.save(new Task("Set up development environment", "COMPLETED"));
           taskRepository.save(new Task("Build first REST endpoint",      "IN_PROGRESS"));
           taskRepository.save(new Task("Integrate Spring Data JPA",      "PENDING"));
       }
   }
}
```

From the above, the **@Component** annotation registers this class as a Spring-managed bean. The **CommandLineRunner** interface declares a single **run** method that Spring Boot calls after the application context is fully initialised but before it begins accepting HTTP requests. This timing is important, because by the time **run** executes, the **tasks** table exists in the database and the **TaskRepository** bean is ready for use.

#### Guarding against Duplicate Seed Data

Within the run method, the taskRepository.count() call issues a SELECT COUNT(\*) FROM tasks query and returns the number of rows currently in the table. The if guard ensures the seed data is inserted only when the table is empty. Without this guard, every restart would add a duplicate set of three tasks and the table would grow unboundedly.

The **taskRepository.count()** call inside the run method issues a SELECT COUNT(\*) FROM tasks query before any insert is attempted. If the count is zero, the table is empty and it is safe to seed. If the count is greater than zero, the table already has rows from a previous run or an import, and the seed block is skipped entirely. This guard is essential because the **CommandLineRunner** interface runs every time the application starts. Without the guard, each restart would add another three tasks to the table, and after ten restarts we would have thirty tasks in the database, nine of which are duplicates.

The H2 in-memory database discards all data on shutdown, so in practice the count() check evaluates to zero at every startup during development. Its real value is forward-looking. If we later switch to a persistent database such as **PostgreSQL** for local development, or if we reuse the **DataInitializer** in a shared integration test environment, the guard prevents data accumulation without any code change. The pattern of checking for existing data before seeding is a widely used convention in Spring Boot applications that use **CommandLineRunner** for initialisation, and it scales cleanly from a simple count check to a more sophisticated upsert strategy as the application matures.

### Updating TaskController to Use Repository

#### Replacing In-Memory List with Repository Calls

The controller still returns the hardcoded in-memory list from Chapter 1. We now update it to delegate all data access to the **TaskRepository** and add a **POST** endpoint for creating new tasks.

We will replace the content of TaskController.java with the following.

```java
package com.gitforgits.taskmanager.controller;
import com.gitforgits.taskmanager.config.TaskManagerProperties;
import com.gitforgits.taskmanager.model.Task;
import com.gitforgits.taskmanager.repository.TaskRepository;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
TaskController
@RequestMapping("/api/tasks")
public class TaskController {
   private final TaskRepository        taskRepository;
   private final TaskManagerProperties properties;
   public TaskController(TaskRepository taskRepository,
                         TaskManagerProperties properties) {
       this.taskRepository = taskRepository;
       this.properties     = properties;
   }
   @GetMapping
   public List<Task> getAllTasks() {
       return taskRepository.findAll();
   }
   @PostMapping
    public Task createTask(@RequestBody Task task) {
       return taskRepository.save(task);
   }
   @GetMapping("/status/{status}")
    public List<Task> getTasksByStatus(@PathVariable String status) {
       return taskRepository.findByStatus(status);
   }
   @GetMapping("/info")
   public Map<String, String> getApiInfo() {
       return Map.of(
           "version",  properties.apiVersion(),
           "maxTasks", String.valueOf(properties.maxTasks())
       );
   }
}
```

The constructor now declares two parameters. One is the **TaskRepository** and the other is **TaskManagerProperties**. The Spring Boot's dependency injection engine resolves both beans and injects them when the controller is instantiated. The two dependencies in the same constructor is entirely normal and does not compromise testability.

The **getAllTasks** method now calls **taskRepository.findAll()**, which issues a **SELECT \* FROM tasks** SQL query and returns the results as a **List\<Task>**. The change from the hardcoded **List.of(...)** to the repository call is a single-line swap, and the endpoint signature stays exactly the same. The API consumers see no difference, as they still send **GET /api/tasks** and receive a JSON array in response.

#### POST Endpoint for Creating Tasks

The **createTask** method handles **POST /api/tasks**. The **@RequestBody** annotation tells Spring Boot to read the HTTP request body, parse it as JSON, and deserialise it into a **Task** object. The method then calls **taskRepository.save(task)**, which issues an **INSERT INTO tasks** statement, and returns the saved **Task**, including the database-generated **id**. This gives the caller confirmation that the task was persisted and the exact identifier the database assigned to it. The @**RequestBody** annotation on the task parameter tells Spring Boot to read the HTTP request body, parse it as JSON, and use the auto-configured Jackson **ObjectMapper** to deserialise it into a Task instance. The **ObjectMapper** uses the setter methods and the no-argument constructor we defined on the Task class to build the object. It instantiates an empty Task with the no-arg constructor and then calls **setTitle** and **setStatus** with the values from the JSON body. The id field is left null because the client does not supply one, since the database will generate it on insert.

After deserialisation, the **createTask** method passes the Task object to **taskRepository.save(task)**. Because the id field is null, the Hibernate treats this as a new entity and issues an INSERT INTO tasks (title, status) statement. The database generates the primary key through its identity column mechanism and Hibernate reads it back and populates the id field on the returned Task object. The method returns that saved Task directly, so the client receives the full task representation including the database-assigned id in the response body. This confirms to the caller exactly which record was created and what identifier they can use for subsequent GET or DELETE requests.

#### Status Filter Endpoint

The **getTasksByStatus** method handles **GET /api/tasks/status/{status}**. The **@PathVariable** annotation binds the **{status}** segment of the URL path to the **status** parameter. A request to **GET /api/tasks/status/PENDING** sets **status** to **"PENDING"** and the repository returns only the matching tasks.

The **@PathVariable** annotation on the status parameter binds the {status} segment of the URL path to the method parameter at runtime. When a client sends GET /api/tasks/status/PENDING, the Spring Boot extracts the string PENDING from the URL and passes it as the status argument to the **getTasksByStatus** method. The method passes that string to **taskRepository.findByStatus**(status), which issues a SELECT \* FROM tasks WHERE **status = 'PENDING'** query and returns a **List\<Task>** containing only the matching rows.

The status values in our data model are uppercase strings such as PENDING, IN\_PROGRESS, and COMPLETED. The path variable comparison is case-sensitive by default, which means GET /api/tasks/status/pending would return an empty list even if tasks with status PENDING exist in the database. For a production API, we would typically normalise the input in the controller by calling **status.toUpperCase()** before passing it to the repository, or we would use a Java enum for the status field and configure Jackson to serialise enum values as their name strings. We keep the simple String approach in this chapter to stay focused on the persistence layer fundamentals.

### Profile-specific Datasource Configuration

![](figure:9)

**Fig 3.2: Profile-Driven DataSource Selection** In the above fig, we can see how the active profile determines which database the application connects to. The base **application.properties** file holds settings that apply everywhere. The profile-specific overlay adds or overrides the datasource settings for that environment only.

#### Development Profile Datasource

So now, we will open **application-dev.properties** and add the H2 datasource properties:

```java
server.port=8080
logging.level.com.gitforgits=DEBUG
spring.devtools.restart.enabled=true
# Datasource — H2 in-memory
spring.datasource.url=jdbc:h2:mem:taskdb;DB_CLOSE_DELAY=-1
spring.datasource.driver-class-name=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
spring.jpa.hibernate.ddl-auto=create-drop
spring.h2.console.enabled=true
```

The **spring.datasource.url** property is the JDBC connection string for H2. The **mem:taskdb** portion tells H2 to create an in-memory database named **taskdb**. The **DB\_CLOSE\_DELAY=-1** parameter keeps the database open for as long as the JVM runs. Without it, the H2 closes the database as soon as the last connection is released, which causes failures mid-session when connection pooling briefly returns all connections to the pool.

The **spring.jpa.hibernate.ddl-auto=create-drop** property instructs Hibernate to create the **tasks** table on startup and drop it on shutdown. This suits development perfectly because the schema always reflects the current state of the entity classes.

Also, the **spring.h2.console.enabled=true** property activates H2's built-in web console, available at **http://localhost:8080/h2-console** while the application runs.

#### Production Profile Datasource

Similar to development profile, we will now open **application-prod.properties** and add the PostgreSQL datasource configuration:

```java
server.port=9090
logging.level.com.gitforgits=WARN
spring.devtools.restart.enabled=false
# Datasource — PostgreSQL
spring.datasource.url=jdbc:postgresql://localhost:5432/taskmanager
spring.datasource.driver-class-name=org.postgresql.Driver
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
spring.jpa.hibernate.ddl-auto=validate
```

Here, the **spring.datasource.url** property contains the JDBC connection string for a **PostgreSQL** instance running on the default port **5432**, targeting a database named **taskmanager**. In a cloud deployment this URL references the hostname of the managed database service instead of **localhost**.

The **spring.jpa.hibernate.ddl-auto=validate** property tells Hibernate to compare the entity definitions against the existing schema at startup and raise an error if they do not match, but to make no structural changes to the database. In production, the schema changes travel through a dedicated migration tool such as Flyway or Liquibase rather than through Hibernate, ensuring that each change is versioned, reviewed, and applied in a controlled and reversible sequence.

### Derived Query Methods

#### Spring Data Parsing Method Names

In the following figure, the Spring Data parses a method name into SQL. The method name **findByStatus** breaks into four tokens, like **find** becomes **SELECT**, **By** introduces the **WHERE** clause, **Status** names the column, and the method parameter provides the bind value.

![](figure:10)

##### Fig 3.3: Derived Query Method Resolution

#### Extending Query Vocabulary

The naming convention supports a rich vocabulary. The method **findByStatusAndTitle** generates WHERE **status = ?** AND **title = ?** with two parameters. The method **findByStatusOrderByTitleAsc** appends ORDER BY title ASC. The method **countByStatus** generates SELECT COUNT(\*) FROM tasks WHERE **status = ?** and returns a Long. All of this happens without writing a single line of SQL or JPQL. As the query becomes complex enough that the naming convention would produce an unwieldy method name, the Spring Data also supports the **@Query** annotation, where we write JPQL explicitly, but for the Task Manager API's current needs, the derived method is the cleaner choice. The keyword **existsByTitle** generates an existence check that returns a boolean, which is more efficient than loading the full list and checking **isEmpty**() when we only need to know whether a matching record is present. For compound conditions, keywords such as Or, Not, Like, GreaterThan, and Between are all part of the naming vocabulary. When a derived query method name would grow too long to remain readable, we can switch to the **@Query** annotation and supply a JPQL statement directly. For the Task Manager API at this stage, **findByStatus** is sufficient, but the broader vocabulary prepares us for more complex filtering requirements as the application evolves.

After all the changes in this chapter, the project tree will look something like the following:

![](figure:11)

The **init** and **repository** packages are new, and the repository package holds all data-access interfaces. This chapter replaced the in-memory task list with a proper database-backed persistence layer. We converted the Task record into a JPA entity with **@Entity, @Id,** and **@GeneratedValue** annotations, giving Hibernate everything it needs to map the class to the tasks table. We created **TaskRepository** by extending **JpaRepository,** which gave us a full suite of CRUD methods and the ability to declare the derived query method **findByStatus** with no implementation code.

Later, we added a **DataInitializer** to seed the database on each development startup. We updated **TaskController** to delegate all data access to the repository and added a POST /api/tasks endpoint for creating new tasks. We then configured profile-specific datasources, like H2 with create-drop for development, and **PostgreSQL** with validate for production, so that switching environments requires only a profile flag.

# CHAPTER 4 THREADS, RESPONSES AND OBSERVABILITY

The Spring Boot 4.0 is not a cosmetic release. It targets Java 21, Spring Framework 7.0, and Jakarta EE 11, and with those dependencies come three features that meaningfully change how we build and operate REST APIs. The first is virtual thread support, which lets a single JVM handle far more concurrent requests without requiring us to rewrite any application code. The second is structured error responses through the Problem Details standard, which replaces the inconsistent ad-hoc JSON that most Spring applications return when something goes wrong. The third is an updated observability stack built on Micrometer, which gives us production-grade health checks and metrics through Spring Boot Actuator.

Within this chapter, we integrate all three features into the Task Manager API. By the end, the application handles concurrency efficiently, returns standard-compliant error bodies that API consumers can parse programmatically, and exposes a /actuator/health endpoint that a monitoring system can poll.

### Virtual Threads

#### Limitations of Platform Threads

The traditional Java web servers handle each HTTP request on an OS (platform) thread. The OS threads are expensive, as the JVM can comfortably maintain hundreds, but thousands of concurrent requests exceed that limit. When all threads are blocked waiting on database queries or network calls, new requests queue up and latency spikes. The scaling past this ceiling means adding more machines.

![](figure:12)

**Fig 4.1: Platform Threads vs Virtual Threads** The above figure 4.1 compares the two models. If you recognize, under the platform thread model, a fourth concurrent request blocks because no thread is available. And, under the virtual thread model, each request runs on its own lightweight virtual thread. There are thousands of virtual threads that can exist simultaneously because they are managed by the JVM, not the OS. The JVM parks it and reassigns the underlying OS carrier thread to another virtual thread instantly. The carrier thread pool stays small; the virtual thread pool is effectively unlimited.

#### Virtual Thread Model in Spring Boot 4.0

The Java 21 introduced virtual threads as a stable feature through Project Loom, and the Spring Boot 4.0 integrates them into the embedded Tomcat server with a single property.

The Spring Boot 4.0 activates virtual threads for the embedded Tomcat server through the single property **spring.threads.virtual.enabled=true**. When this property is set, the Spring Boot configures Tomcat to create a new virtual thread for each incoming HTTP request rather than pulling a thread from the fixed OS thread pool. The application code in our controllers, repositories, and service classes continues to execute on a thread in the same linear, blocking style as always. From the application developer perspective, the programming model is identical, as only the underlying thread type changes.

We can verify that virtual threads are active by adding a diagnostic log statement to any controller method. A call to **Thread.currentThread**().**toString()** inside **getAllTasks** will print a thread name that begins with **VirtualThread** when virtual threads are active. The **VirtualThread** prefix and the **ForkJoinPool** carrier thread reference in the output confirm that Tomcat dispatched the request on a virtual thread. We demonstrate this verification step in Chapter 4 and then remove the diagnostic code before continuing, because the confirmation is for our own understanding rather than for production use.

#### Enabling Virtual Threads

We will open **application.properties** and add the following line.

```java
spring.threads.virtual.enabled=true
```

That one line is the entire change. The Spring Boot detects the property at startup and configures Tomcat to dispatch each incoming request on a new virtual thread instead of pulling a thread from the fixed OS thread pool. No changes to the controller, the repository, or any other application code are necessary. The thread-per-request model that developers have always written against continues to work exactly as before. The only difference is that threads are now cheap enough to create one per request without exhausting the JVM.

To confirm the change took effect, we will add a diagnostic log line to **getAllTasks**.

```java
@GetMapping
public List<Task> getAllTasks() {
   System.out.println("Thread: " + Thread.currentThread());
   return taskRepository.findAll();
}
```

Next, we will start the application and send a request.

```java
curl http://localhost:8080/api/tasks
```

The console prints output similar to the following.

```java
Thread: VirtualThread[#38,tomcat-handler-0]/runnable@ForkJoinPool-1-worker-1
```

The prefix **VirtualThread** confirms that Tomcat dispatched the request on a virtual thread.

### Structured Error Responses with Problem Details

When the Task Manager API receives a request for a task that does not exist, the current code throws an exception and Spring Boot returns a generic error JSON. The response is inconsistent and not machine-readable in a standardised way. Different services produce different error shapes, which forces API consumers to write custom parsing logic for each service they integrate with.

The RFC 7807 defines the Problem Details standard, like a fixed JSON structure for HTTP error responses with a well-known **Content-Type** of **application/problem+json**. The Spring Boot 4.0 includes first-class support for this standard through the **ProblemDetail** class.

![](figure:13)

##### Fig 4.2: Problem Details Error Response Flow

The above figure shows the flow. Here, an exception thrown anywhere in the controller reaches the **@RestControllerAdvice** handler, which constructs a **ProblemDetail** object, serialises it, and returns it as the response body with the correct **Content-Type**.

A **ProblemDetail** response body contains the following standard fields:

- **type** is a URI that identifies the problem type;

- **title** is a short human-readable summary;

- **status** is the HTTP status code as an integer;

- **detail** is a longer human-readable explanation specific to this occurrence; and

- **instance** is a URI identifying this specific occurrence of the problem. The Spring Boot populates **type**, **title**, and **status** automatically from the exception and the HTTP status we provide. We supply **detail** ourselves.

#### Adding Custom Exception

Now, we will create a new exception class in an exception package.

```java
package com.gitforgits.taskmanager.exception;
public class TaskNotFoundException extends RuntimeException {
   private final Long taskId;
   public TaskNotFoundException(Long taskId) {
       super("Task not found: " + taskId);
       this.taskId = taskId;
   }
   public Long getTaskId() {
       return taskId;
   }
}
```

In the above, the class extends **RuntimeException**, which means callers do not need to declare it in a **throws** clause. The **taskId** field stores the identifier of the task that was not found, so the exception handler can include it in the error response.

#### Adding Global Exception Handler

Next, we will create the file **GlobalExceptionHandler.java** in the exception package.

```java
package com.gitforgits.taskmanager.exception;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.net.URI;
@RestControllerAdvice
public class GlobalExceptionHandler {
   @ExceptionHandler(TaskNotFoundException.class)
   public ProblemDetail handleTaskNotFound(TaskNotFoundException ex) {
       ProblemDetail problem = ProblemDetail
               .forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
       problem.setType(URI.create("https://api.taskmanager.com/errors/task-not-found"));
       problem.setTitle("Task Not Found");
       problem.setProperty("taskId", ex.getTaskId());
       return problem;
   }
}
```

The **@RestControllerAdvice** annotation designates this class as a cross-cutting exception handler that applies to every **@RestController** in the application. The **@ExceptionHandler(TaskNotFoundException.class)** annotation registers the method as the handler for any **TaskNotFoundException** that escapes a controller method. Within the method, the **ProblemDetail.forStatusAndDetail** creates a ProblemDetail instance pre-populated with the HTTP 404 status and the exception's message as the detail field. We then set a type URI. A stable URL that documents this category of error, and a short title. The **setProperty** call adds a custom taskId field to the response body beyond the five standard fields, giving the client enough information to build a useful error message or retry with a corrected identifier.

The Spring Boot serialises the **ProblemDetail** object to JSON and sets the response **Content-Type** to **application/problem+json** automatically.

#### Exposing Findable Endpoint

Next, we will add a **GET /api/tasks/{id}** endpoint to **TaskController** that throws the custom exception when the task is absent.

So here, within TaskController.java, we will add inside the class body:

```java
import com.gitforgits.taskmanager.exception.TaskNotFoundException;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.Optional;
@GetMapping("/{id}")
public Task getTaskById(@PathVariable Long id) {
   return taskRepository.findById(id)
           .orElseThrow(() -> new TaskNotFoundException(id));
}
```

The **taskRepository.findById(id)** call returns an **Optional\<Task>**. The **orElseThrow** call on the **Optional** either unwraps the task if it is present or throws the **TaskNotFoundException** if it is absent. The Spring's **DispatcherServlet** catches the unchecked exception, routes it to the **GlobalExceptionHandler**, and the handler returns the structured error response.

We then request a task that does not exist.

```java
curl -i http://localhost:8080/api/tasks/999
```

It gives the following response:

HTTP/1.1 404 Content-Type: application/problem+json

{ "type": "https://api.taskmanager.com/errors/task-not-found", "title": "Task Not Found", "status": 404, "detail": "Task not found: 999", "instance": "/api/tasks/999", "taskId": 999 } The response carries the standard Problem Details fields alongside the custom **taskId** property. Any HTTP client that understands RFC 7807 can parse this response without knowledge of the Task Manager API's internal structure.

### Observability with Actuator and Micrometer

The Spring Boot Actuator exposes a set of HTTP endpoints under /actuator/. The three most commonly used are /actuator/health, which reports whether the application and its dependencies are operational; /actuator/metrics, which exposes JVM statistics, HTTP request counts and latencies, and database pool metrics; and /actuator/info, which returns application metadata.

![](figure:14)

##### Fig 4.3: Actuator and Micrometer Observability Stack

The above figure shows how the observability stack is organised. The Micrometer sits beneath the metrics endpoint as a vendor-neutral façade. It collects measurements from the application and publishes them to whichever monitoring system is configured.

#### Adding Actuator Dependency

Next, we will add **spring-boot-starter-actuator** to **pom.xml**.

```java
<dependency>
   <groupId>org.springframework.boot</groupId>
   <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
```

The Spring Boot auto-configures the Actuator endpoints as soon as this dependency is on the classpath. No additional annotations or configuration classes are needed.

#### Configuring Actuator Endpoints

By default, only the **/actuator/health** is exposed over HTTP. For a development environment, exposing all endpoints helps us explore what Micrometer collects. So here, we will add the following properties to **application-dev.properties**:

```java
management.endpoints.web.exposure.include=health,info,metrics
management.endpoint.health.show-details=always
```

The **management.endpoints.web.exposure.include** property specifies which endpoints are accessible over HTTP as a comma-separated list. We can expose the three that are most useful during development, like the **health**, **info**, and **metrics**. In a production configuration this list would be restricted to **health** alone, or the entire management port would be firewalled from public traffic.

The **management.endpoint.health.show-details=always** property makes the health endpoint return the status of each individual health contributor. The database connection, the disk space check, and any custom contributors we add, rather than just the top-level UP or DOWN summary. In production, the **show-details** would typically be set to when-authorized so that unauthenticated callers see only the summary.

#### Querying Health Endpoint

Now here, we will restart the application with the development profile active and query the health endpoint.

```java
curl http://localhost:8080/actuator/health | python3 -m json.tool
{
  "status": "UP",
  "components": {
   "db": {
     "status": "UP",
     "details": {
       "database": "H2",
       "validationQuery": "isValid()"
     }
   },
   "diskSpace": {
     "status": "UP",
     "details": {
       "total": 499963174912,
       "free":  312054472704,
       "threshold": 10485760,
       "exists": true
     }
   },
   "ping": {
     "status": "UP"
   }
 }
}
```

From the above script, the Spring Boot Actuator automatically detects the H2 datasource and includes a **db** contributor that verifies the connection is live. The **diskSpace** contributor checks that the filesystem has more than the threshold of 10 MB free. The **ping** contributor is always **UP** if the application context started successfully. If any contributor reports **DOWN**, the top-level **status** changes to **DOWN** and a well-configured load balancer can stop routing traffic to this instance.

#### Querying Metrics Endpoint

The metrics endpoint lists every measurement Micrometer is collecting as below:

```java
curl http://localhost:8080/actuator/metrics
{
  "names": [
   "http.server.requests",
   "jvm.memory.used",
   "jvm.memory.max",
   "jvm.threads.live",
   "hikaricp.connections.active",
   "hikaricp.connections.pending",
   "process.cpu.usage",
   ...
 ]
}
```

We will now retrieve the value for a specific metric by appending its name to the path.

```java
curl http://localhost:8080/actuator/metrics/http.server.requests
{
  "name": "http.server.requests",
  "measurements": [
   {"statistic": "COUNT",      "value": 12.0},
   {"statistic": "TOTAL_TIME", "value": 0.341},
   {"statistic": "MAX",        "value": 0.048}
 ],
  "availableTags": [
   {"tag": "exception", "values": ["TaskNotFoundException", "none"]},
   {"tag": "method",    "values": ["GET", "POST"]},
   {"tag": "status",    "values": ["200", "404"]},
   {"tag": "uri",       "values": ["/api/tasks", "/api/tasks/{id}"]}
 ]
}
```

Here, the **http.server.requests** metric breaks down request counts, total time, and peak time across every combination of HTTP method, URI template, status code, and exception type.

#### Adding Application Metadata to Info Endpoint

The **/actuator/info** endpoint returns an empty body by default. We can populate it from **application.properties**:

```java
info.app.name=Task Manager API
info.app.version=2.0.0
info.app.description=A beginner-friendly Spring Boot 4.0 sample application
```

Here, any property whose key begins with **info.** is automatically included in **/actuator/info** response when the **InfoContributor** is active. We do also need to enable the **info** endpoint explicitly in **application-dev.properties**:

```java
curl http://localhost:8080/actuator/info
{
  "app": {
   "name":        "Task Manager API",
   "version":     "2.0.0",
    "description": "A beginner-friendly Spring Boot 4.0 sample application"
 }
}
```

This metadata is very useful in automated deployment pipelines that query running instances to verify the correct version was deployed.

After trying all this, our project tree gains two new packages, and the folder structure would be something like this:

![](figure:15)

The **exception** package holds both the custom exception and the global handler. When we keep them together, it means that all error-handling logic will be locatable in single place. This chapter integrated three of Spring Boot 4.0's most significant features into the Task Manager API. We enabled virtual threads with **spring.threads.virtual.enabled=true**, which allows Tomcat to create one lightweight virtual thread per request and handle far more concurrency than the fixed OS thread pool permits. We implemented structured error responses using **ProblemDetail**, the RFC 7807 standard, so that the **GET /api/tasks/{id}** endpoint returns a machine-parseable JSON error body with the correct **Content-Type** when a task is not found.

We also added Spring Boot Actuator and configured the **health**, **metrics**, and **info** endpoints, which together give us a health check suitable for a load balancer, per-endpoint latency and error-rate measurements from Micrometer, and application metadata exposed over HTTP. In the next chapter, we will learn to secure Task Manager API with Spring Security 7.0, wherein we will learn to add HTTP Basic authentication to protect the write endpoints while leaving the read endpoints publicly accessible.

# CHAPTER 5 SECURING API WITH SPRING SECURITY

As the de facto security layer for Spring Boot applications, the Spring Security 7.0 gives us authentication, authorization, and protection against common web exploits through a filter chain that sits in front of every incoming HTTP request. In this chapter, we will integrate Spring Security into the Task Manager API, configure HTTP Basic authentication, and define a security policy that protects the write endpoints while keeping the read endpoints open to all callers.

We will also set up a **BCrypt**-encoded in-memory user for the development profile. At the end of this chapter, the API will reject unauthenticated **POST** requests with a **401 Unauthorized** response, challenge the caller with a **WWW- Authenticate** header, and accept properly authenticated requests through the standard HTTP Basic mechanism. All of the code we write here builds directly on the Task Manager API we assembled across the previous four chapters.

### Adding Dependency

#### Spring Security Starter

To bring Spring Security into the project, we must add a single starter dependency to **pom.xml**. The starter pulls in Spring Security's core library, the web security integration that hooks into Spring MVC's **DispatcherServlet**, and the auto-configuration that applies a default security policy the moment the JAR is on the classpath.

So, to start with, we will first add the following entry inside the **\<dependencies>** block of **pom.xml**.

```java
<dependency>
   <groupId>org.springframework.boot</groupId>
   <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

#### What Starter Activates?

Once the dependency is on the classpath, the Spring Boot's autoconfiguration activates immediately the next time we start the application. We do not write any Java code yet; the auto-configuration alone is enough to lock down every endpoint with a generated password that Spring Boot prints to the console at startup. We will observe this default behavior in the next section before replacing it with our own configuration.

The moment spring-boot-starter-security appears on the classpath, the Spring Boot security auto-configuration activates without any additional annotation or configuration class. The auto-configuration creates a default **SecurityFilterChain** that requires authentication for every URL in the application, generates a random password for a default user named user, and prints that password to the console at startup. This default behaviour is intentionally strict: it is better to lock everything by default and relax it deliberately than to leave endpoints unprotected because a developer forgot to write a security rule. The default configuration also activates HTTP Basic authentication, form-based login, and CSRF protection simultaneously. For a REST API, the form-based login page and CSRF protection are unnecessary, and the generated password is unsuitable for real users. We therefore replace the default configuration with a custom **SecurityFilterChain** bean in the Configuring the Security Policy section. The moment Spring Boot detects our custom bean, it backs off the auto-configured default and uses our rules instead.

### Default Security Behavior

#### Auto-Generated Credentials

Now, before we write any custom configuration, we must see what Spring Security does out of the box so that we understand what we are replacing and why. At startup, the Spring Boot prints a message similar to the following in the startup logs.

We can now start the application and observe the startup output.

```java
./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=dev
```

Among the startup logs, a line similar to the following will appear.

```java
Using generated security password: 3e4f9a2b-8c1d-4f7e-b2a6-5d3c7e9f1b0a
```

The password changes on every restart, which makes the default configuration unsuitable for a real application. Its purpose is to verify that security is active while we set up a proper user store.

#### Observing Default Lock-Down

With the auto-generated password in place, every HTTP request to every endpoint now requires credentials, regardless of whether the endpoint is a read or a write operation. The auto-configuration does not distinguish between them. We can verify this behavior by querying the tasks endpoint without supplying any credentials.

For this, we will open a second shell and send the following unauthenticated request to confirm the rejection.

```java
curl -i http://localhost:8080/api/tasks
```

The server will respond with a **401** status and the authentication challenge header.

HTTP/1.1 401 WWW-Authenticate: Basic realm="Realm" In the above, the **WWW-Authenticate: Basic realm="Realm"** header tells the HTTP client that this server expects HTTP Basic credentials. This is the standard challenge mechanism defined in RFC 7617. Our custom configuration, which we will write in the next section, will keep this mechanism for the write endpoints but lift the restriction from the read endpoints so that callers can retrieve task lists without providing a username and password.

### Spring Security Filter Chain

#### Sequence of Security Filters

The following figure shows how Spring Security's filter chain processes every incoming HTTP request.

![](figure:16)

**Fig 5.1: Spring Security Filter Chain** Here, the chain is a sequence of filters that execute in a fixed order before the request reaches the **DispatcherServlet**. The **SecurityContextPersistenceFilter** restores any existing authentication from the session. The **BasicAuthenticationFilter** reads the **Authorization** header and authenticates the credentials against the configured user store. The **ExceptionTranslationFilter** catches any **AccessDeniedException** and converts it to the appropriate HTTP error response.

The chain executes a fixed sequence of filter objects in order. The **SecurityContextPersistenceFilter** runs first and attempts to restore any existing authentication from the HTTP session. For a stateless REST API that uses HTTP Basic authentication, there is no session, so this filter finds nothing and moves on. The BasicAuthenticationFilter runs next and reads the Authorization header. If the header is present, it decodes the Base64 credentials, compares them against the configured user store, and populates the **SecurityContextHolder** with an authenticated principal if the credentials are valid.

The **ExceptionTranslationFilter** runs later in the chain and acts as the error handler for security exceptions. When the **AuthorizationFilter** at the end of the chain throws an **AccessDeniedException** because the caller lacks the required role, the **ExceptionTranslationFilter** intercepts that exception and converts it to the appropriate HTTP error response. For an unauthenticated caller it returns 401 Unauthorized with a WWW-Authenticate header. For an authenticated caller who lacks the required role it returns 403 Forbidden.

#### AuthorizationFilter Rules

At the very end of the chain, the **AuthorizationFilter** evaluates the authorization rules we define in our **SecurityFilterChain** bean and either grants access or throws an **AccessDeniedException**. This architecture means we can plug custom filters anywhere in the chain, which gives us flexibility for features such as JWT token validation or request logging without touching the core security logic. We will rely on the default chain ordering throughout this chapter. The **AuthorizationFilter** is the last filter in the chain and the one that evaluates the authorization rules we define in our **SecurityFilterChain** bean. It receives the current authentication object from the **SecurityContextHolder** and evaluates it against the **requestMatchers** we configured. When the incoming request is a GET to **/api/tasks**, the first matcher, which calls **permitAll()**, matches and the filter grants access without checking the principal roles at all. When the incoming request is a POST to **/api/tasks**, no **permitAll()** matcher covers it, so the **anyRequest().hasRole("ADMIN")** rule applies and the filter checks whether the authenticated principal carries the ADMIN role.

The Spring Security evaluates matchers in declaration order and stops at the first match. This means the order of the rules in our **SecurityFilterChain** matters significantly. If we placed the **anyRequest().hasRole("ADMIN")** rule before the **permitAll()** matchers, the Spring Security would evaluate it first, find that it matches every request, and never reach the more permissive rules below it. Every GET request would receive 401 regardless of our intent. The rule of thumb is to place more specific matchers before more general ones, which is why our **permitAll()** rules for specific URL patterns always appear before the **anyRequest()** catch-all.

### Configuring Security Policy

#### Creating SecurityConfig Class

Moving on, now to replace the default "lock everything" policy with our own rules, we need to create a **@Configuration** class that exposes a **SecurityFilterChain** bean. So here, the Spring Boot detects this bean at startup and uses it instead of the auto-configured default. We will create a new package named **security** inside **com.gitforgits.taskmanager** and add the configuration class there, consistent with the package structure we have established in earlier chapters.

We can place a **SecurityConfig** inside a dedicated security package under **com.gitforgits.taskmanager.security**. The **@Configuration** annotation marks the class as a source of bean definitions for the Spring application context. The **@EnableWebSecurity** annotation imports the Spring Security web infrastructure and disables the auto-configured default **SecurityFilterChain**.

The **filterChain** method is annotated with **@Bean** and accepts an **HttpSecurity** parameter. The Spring Boot dependency injection engine provides the **HttpSecurity** builder automatically because it is a bean registered by the **@EnableWebSecurity** infrastructure. We use the builder fluent API to configure three aspects of our security policy: the authorization rules through **authorizeHttpRequests**, the authentication mechanism through **httpBasic**, and the CSRF policy through csrf. The method concludes with **http.build(),** which materialises the configuration into a **SecurityFilterChain** object that Spring Security installs in the servlet container.

#### Defining Authorization Rules

Our security policy is going to follow two rules, in which the first rule permits any **GET** request to the API without credentials, covering the **/api/tasks**, **/api/tasks/{id}**, **/api/tasks/status/{status}**, and **/api/tasks/info** endpoints that callers need for reading tasks and retrieving API metadata. And, the second rule requires HTTP Basic authentication with the **ADMIN** role for any **POST** request that creates new data.

So here, we will create **SecurityConfig.java** inside **security/** as shown below:

```java
package com.gitforgits.taskmanager.security;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
@EnableWebSecurity
public class SecurityConfig {
   @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
          .authorizeHttpRequests(auth -> auth
               .requestMatchers(HttpMethod.GET,
                       "/api/tasks/**",
                       "/actuator/health",
                       "/actuator/info").permitAll()
               .anyRequest().hasRole("ADMIN")
           )
           .httpBasic(Customizer.withDefaults())
           .csrf(csrf -> csrf.disable());
       return http.build();
   }
}
```

Here, the **@Configuration** annotation tells Spring Boot that this class contains bean definitions. The **@EnableWebSecurity** annotation activates Spring Security's web security support and imports the default Spring Security configuration as a base. We can then override what we need by declaring our own **SecurityFilterChain** bean through the method annotated with **@Bean**. The Spring Boot replaces the auto-configured chain with this one at startup. And ,the **authorizeHttpRequests** lambda defines the authorization rules. Here, the first rule uses **requestMatchers** to match any **GET** request to **/api/tasks/\*\***, **/actuator/health**, and **/actuator/info**, and calls **permitAll()** to allow those requests without any credentials. The **/\*\*** wildcard covers all sub-paths, so **/api/tasks/1**, **/api/tasks/status/PENDING**, and **/api/tasks/info** all match. The second rule, **anyRequest().hasRole("ADMIN")**, applies to every request the earlier matcher did not capture and requires the caller to have the **ADMIN** role.

#### Enabling HTTP Basic and Disabling CSRF

The **httpBasic(Customizer.withDefaults())** call enables HTTP Basic authentication with the default settings. The Spring Security will return a **WWW-Authenticate: Basic** header on any **401** response, prompting standard HTTP clients to supply a username and password on the next attempt. The **csrf(csrf -> csrf.disable())** call turns off CSRF (Cross-Site Request Forgery) protection for the REST API. We disable it because REST APIs that use HTTP Basic authentication are stateless; they do not issue session cookies, so CSRF attacks targeting session cookies do not apply.

The HTTP Basic authentication is defined in RFC 7617 and works by encoding the username and password as a Base64 string and sending it in the Authorization header of every request. The format is Authorization: Basic followed by the Base64-encoded username:password pair. The Spring Security **BasicAuthenticationFilter** reads this header, decodes it, and verifies the credentials against the configured **UserDetailsService**. If the credentials are valid, the Spring Security populates the **SecurityContextHolder** with an authenticated principal for the duration of that request. HTTP Basic is stateless by design: each request carries its own credentials, and the server maintains no session between requests.

The CSRF protection defends against attacks where a malicious website tricks a browser into submitting a state-changing request to our server using the user existing session cookie. This attack vector does not apply to REST APIs that use HTTP Basic authentication because HTTP Basic credentials are not stored in cookies. A malicious website cannot access the Authorization header that a legitimate client sends programmatically. If we disable the CSRF protection with **csrf(csrf -> csrf.disable())**, then there will be no security cost for our stateless REST API, and it avoids the overhead of validating a CSRF token on every state-changing request.

### Setting up User Store

#### Choosing BCrypt as Hashing Algorithm

With the authorization rules in place, we now need at least one user for the application to authenticate against. In a production system, users are stored in a database, and Spring Security queries that database through a **UserDetailsService** implementation. For the development profile of the Task Manager API, an in-memory user store is sufficient. We will add two more beans to **SecurityConfig.java** that define a single **ADMIN** user whose password is encoded with **BCrypt**.

We will use **BCrypt** as the password hashing algorithm. **BCrypt** is a deliberately slow one-way hash function designed for password storage. Its built-in work factor means each hash computation takes a configurable amount of time, which makes brute-force dictionary attacks prohibitively slow even for an attacker who obtains the hashed values from a database. The Spring Security's **BCryptPasswordEncoder** generates and verifies **BCrypt** hashes and is the recommended choice for any new Spring Boot application.

#### Adding PasswordEncoder and UserDetailsService Beans

We can now update **SecurityConfig.java** to add the **PasswordEncoder** and **UserDetailsService** beans as shown below.

```java
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
// Add these two beans inside SecurityConfig
@Bean
public PasswordEncoder passwordEncoder() {
   return new BCryptPasswordEncoder();
}
@Bean
public UserDetailsService userDetailsService(PasswordEncoder encoder) {
   var user = User.withUsername("admin")
           .password(encoder.encode("admin123"))
           .roles("ADMIN")
           .build();
   return new InMemoryUserDetailsManager(user);
}
```

Here, the **passwordEncoder** bean provides the hashing strategy for the entire application. We declare it as a separate bean so that Spring Security can resolve it automatically when encoding and comparing passwords. The **userDetailsService** bean creates a single user named **admin** with the role **ADMIN** and the password **admin123** hashed through the **BCryptPasswordEncoder**. The **InMemoryUserDetailsManager** holds this user in memory and serves it to Spring Security's authentication machinery each time a request arrives with credentials.

### Complete SecurityConfig

We will now view the complete **SecurityConfig.java** file with the filter chain and both the user store beans assembled together.

```java
package com.gitforgits.taskmanager.security;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
@EnableWebSecurity
public class SecurityConfig {
   @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
          .authorizeHttpRequests(auth -> auth
               .requestMatchers(HttpMethod.GET,
                       "/api/tasks/**",
                       "/actuator/health",
                       "/actuator/info").permitAll()
               .anyRequest().hasRole("ADMIN")
           )
           .httpBasic(Customizer.withDefaults())
           .csrf(csrf -> csrf.disable());
       return http.build();
   }
   @Bean
   public PasswordEncoder passwordEncoder() {
       return new BCryptPasswordEncoder();
   }
   @Bean
   public UserDetailsService userDetailsService(PasswordEncoder encoder) {
       var user = User.withUsername("admin")
               .password(encoder.encode("admin123"))
               .roles("ADMIN")
               .build();
       return new InMemoryUserDetailsManager(user);
   }
}
```

When we read the complete **SecurityConfig** class, we should note that all security policy decisions live in one file. The **filterChain** bean defines who can access which URLs and under what authentication scheme. The **passwordEncoder** bean defines how passwords are hashed and verified. The **userDetailsService** bean defines the set of valid users and their roles. This concentration of security configuration is intentional: a developer reviewing the security posture of the application needs to read only one class to understand the complete picture.

We should also note what is absent from **SecurityConfig**: there are no references to controllers, repositories, or domain classes. The security configuration is fully orthogonal to the application logic. In Chapter 6, when we write tests for the secured endpoints, this separation allows us to mock the controller dependencies and test the security rules independently of the database or the business logic. This orthogonality is one of the design strengths of Spring Security filter-chain approach and is worth preserving as the application grows.

### Testing Secured Endpoints

The following figure shows the full HTTP Basic handshake. On the first unauthenticated request the server returns **401** with the challenge header.

![](figure:17)

**Fig 5.2: HTTP Basic Authentication Handshake** On the second request, the client encodes the username and password as a Base64 string and sends it in the **Authorization** header. The Spring Security decodes it, verifies the password against the **BCrypt** hash, assigns the role, and grants access.

![](figure:18)

##### Fig 5.3: Authorization Decision Flow

The above fig maps out the authorization decision tree that our **SecurityFilterChain** implements.

At this point, we are ready to test the full security configuration against the running application. So here, we will start the application with the development profile active as we have done in previous chapters.

```java
./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=dev
```

#### Test 1: Unauthenticated GET (permitted)

First, we will verify that the **GET /api/tasks** endpoint is accessible without credentials, as our **permitAll()** rule specifies. We will run the following **curl** command in a second shell and confirm that the server returns the full list of tasks seeded by the **DataInitializer** with a **200 OK** status code.

```java
curl -i http://localhost:8080/api/tasks
```

The server will respond with the seeded task list and a **200 OK** header.

HTTP/1.1 200 Content-Type: application/json

\[ {"id":2,"title":"Build first REST endpoint","status":"IN\_PROGRESS"}, {"id":3,"title":"Integrate Spring Data JPA","status":"PENDING"} \]

#### Test 2: Unauthenticated POST (rejected)

Next, we will try to confirm that the **POST /api/tasks** endpoint rejects any request that does not include valid credentials.

```java
curl -i -X POST http://localhost:8080/api/tasks \
  -H "Content-Type: application/json" \
  -d '{"title":"Test task","status":"PENDING"}'
```

According to our authorization rule, any request that does not match the **GET** pattern requires the **ADMIN** role, which means unauthenticated **POST** requests should receive a **401 Unauthorized** response along with the **WWW- Authenticate** header challenging the client to supply HTTP Basic credentials. So here, the server will respond with a **401** status and the authentication challenge.

HTTP/1.1 401 WWW-Authenticate: Basic realm="Realm" Content-Type: application/problem+json

{ "type": "about:blank", "title": "Unauthorized", "status": 401, "instance": "/api/tasks" } The Problem Details format from Chapter 4 applies here as well. The Spring Security integrates with the **ProblemDetail** infrastructure to return a structured error body rather than a plain text response.

#### Test 3: Authenticated POST (accepted)

Now, we will send the same **POST** request but include the HTTP Basic credentials for the **admin** user. The **-u** flag in **curl** accepts a **username:password** pair and encodes it as a Base64 **Authorization** header, which is exactly what the HTTP Basic standard specifies. The Spring Security will decode that header, verify the password against the stored **BCrypt** hash, assign the **ADMIN** role to the request context, and grant access to the endpoint.

```java
curl -i -X POST http://localhost:8080/api/tasks \
  -u admin:admin123 \
  -H "Content-Type: application/json" \
  -d '{"title":"Secure new task","status":"PENDING"}'
```

The server will authenticate the request and respond with the persisted task object.

HTTP/1.1 200 Content-Type: application/json

{"id":5,"title":"Secure new task","status":"PENDING"} The database-generated **id** of **5** confirms the task was persisted through the repository layer. All four security scenarios behave exactly as our **SecurityFilterChain** specifies.

After this, the project gains the **security** package.

![](figure:19)

The **security** package holds all security-related configuration in one place. A developer browsing the project can locate the entire security policy by looking at a single class without reading through controller or repository code. This chapter added a security layer to the Task Manager API without touching any of the controller, repository, or configuration code we built in previous chapters. We integrated Spring Security 7.0 through the **spring-boot-starter-security** dependency and observed how the default auto-configuration locks every endpoint immediately. We then replaced the auto-configuration with a custom **SecurityFilterChain** bean that permits unauthenticated **GET** requests to the read endpoints while requiring the **ADMIN** role for any **POST** request.

We set up a **BCrypt**-encoded in-memory user with the **InMemoryUserDetailsManager** and verified the security policy through four distinct **curl** commands that covered all the key scenarios. At the same time, we configured the Actuator health and info endpoints as publicly accessible so that monitoring systems can poll them without authentication. In the next chapter, we will complete the Task Manager API by writing unit tests for the controller and the repository and packaging the application as an executable JAR ready for deployment.

# CHAPTER 6 TESTING AND PACKAGING APPLICATION

Throughout the previous five chapters, we built the Task Manager API layer by layer. We added persistence with Spring Data JPA, structured error handling with RFC 7807 Problem Details, operational observability through Actuator, and role-based access control with Spring Security 7.0. What we have not yet addressed is verifying that all of these components behave correctly under different conditions and edge cases.

In this chapter, we will write automated tests that cover the controller layer, the repository layer, and the full application stack, and we will then package the entire application as a self-contained executable JAR. The Spring Boot 4.0 ships with a powerful testing toolkit assembled on top of **JUnit** 5, Mockito, and **AssertJ**. Rather than forcing us to boot the entire application context for every test we write, the framework provides test slices: focused annotations that load only the portion of the context relevant to the component under test. We will apply three of these slices in sequence, moving from the narrowest scope at the web layer all the way up to a full-context integration test that exercises every component together.

### Preparing Spring Boot Testing

#### Three Test Slices Overview

![](figure:20)

**Fig 6.1: Spring Boot Test Slice Architecture** The figure above illustrates how the three test annotations relate to one another:

- At the outermost ring, the **@SpringBootTest** boots the complete Spring application context, making every bean available and wiring the full security configuration, JPA infrastructure, and web layer together. Inside that, the **@WebMvcTest** loads only controllers, filters, and MVC configuration while keeping repository and service beans out of scope entirely.

- At the innermost ring, the **@DataJpaTest** loads only the JPA layer and replaces the configured datasource with an in-memory H2 database, leaving the web layer untouched.

#### Verifying Test Dependencies

Before writing any test class, we will confirm that our **pom.xml** already contains **spring-boot-starter-test**. This dependency was added automatically when the project was generated at **start.spring.io** in Chapter 1, and it bundles **JUnit** 5, Mockito, **AssertJ**, Hamcrest, and the full Spring Test framework in a single entry. We will open **pom.xml** and locate the following block within the **\<dependencies>** section.

We can verify the test dependency entry:

```java
<dependency>
   <groupId>org.springframework.boot</groupId>
   <artifactId>spring-boot-starter-test</artifactId>
   <scope>test</scope>
</dependency>
```

The **\<scope>test\</scope>** attribute tells Maven to include these libraries only during test compilation and execution. They will not appear in the final executable JAR we will build at the end of this chapter. If the entry is already present in the file, no modification is needed, and we can proceed directly to writing our first test class.

### Testing Controller Layer with @WebMvcTest

#### @WebMvcTest Context Loading

The **@WebMvcTest** annotation instructs Spring Boot to load a slim context that includes only the web layer components: controllers, filters, **@ControllerAdvice** classes, and MVC configuration. When we annotate a test class with **@WebMvcTest(TaskController.class)**, the Spring Boot also loads our **SecurityConfig** from Chapter 5, because **@EnableWebSecurity** is a web-layer concern. All other beans, including **TaskRepository** and **TaskManagerProperties**, are excluded from this context and must be provided as mocks.

![](figure:21)

**Fig 6.2: @WebMvcTest Wiring Diagram** The figure above shows exactly how **MockMvc** slots into the **@WebMvcTest** context. The requests flow through **SecurityFilterChain** before reaching **TaskController**. The two yellow boxes represent beans that are replaced by mocks, and we configure their return values using Mockito's **when(...).thenReturn(...)** pattern inside each test method.

So here, we will create a file **TaskControllerTest.java** at **/controller** with the following script:

```java
package com.gitforgits.taskmanager.controller;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gitforgits.taskmanager.config.TaskManagerProperties;
import com.gitforgits.taskmanager.exception.TaskNotFoundException;
import com.gitforgits.taskmanager.model.Task;
import com.gitforgits.taskmanager.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import java.util.Optional;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
@WebMvcTest(TaskController.class)
class TaskControllerTest {
   @Autowired
   private MockMvc mockMvc;
   @Autowired
   private ObjectMapper objectMapper;
   @MockitoBean
   private TaskRepository taskRepository;
   @MockitoBean
   private TaskManagerProperties taskManagerProperties;
   @Test
   void getAllTasks_returnsTaskList() throws Exception {
       Task task = new Task("Write tests", "PENDING");
       when(taskRepository.findAll()).thenReturn(List.of(task));
       mockMvc.perform(get("/api/tasks"))
              .andExpect(status().isOk())
              .andExpect(jsonPath("$[0].title").value("Write tests"));
   }
   @Test
   void getTaskById_withValidId_returnsTask() throws Exception {
       Task task = new Task("Write tests", "PENDING");
       when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
       mockMvc.perform(get("/api/tasks/1"))
              .andExpect(status().isOk())
              .andExpect(jsonPath("$.title").value("Write tests"));
   }
   @Test
   void getTaskById_withInvalidId_returnsProblemDetail() throws Exception {
       when(taskRepository.findById(99L)).thenReturn(Optional.empty());
       mockMvc.perform(get("/api/tasks/99"))
              .andExpect(status().isNotFound())
              .andExpect(jsonPath("$.title").value("Task Not Found"));
   }
   @Test
   @WithMockUser(roles = "ADMIN")
   void createTask_withAdminRole_returnsCreatedTask() throws Exception {
       Task task = new Task("Deploy application", "PENDING");
       when(taskRepository.save(any(Task.class))).thenReturn(task);
       mockMvc.perform(post("/api/tasks")
              .contentType(MediaType.APPLICATION_JSON)
              .content(objectMapper.writeValueAsString(task)))
              .andExpect(status().isOk())
              .andExpect(jsonPath("$.title").value("Deploy application"));
   }
   @Test
   void createTask_withoutAuthentication_returnsUnauthorized() throws Exception {
       Task task = new Task("Deploy application", "PENDING");
       mockMvc.perform(post("/api/tasks")
              .contentType(MediaType.APPLICATION_JSON)
              .content(objectMapper.writeValueAsString(task)))
              .andExpect(status().isUnauthorized());
   }
}
```

#### Key Observations about Test Setup

There are several important details to observe in this class. The **@MockitoBean** annotation, introduced as the successor to the now-deprecated **@MockBean** in Spring Boot 4.0, registers a Mockito mock directly into the Spring application context, replacing any real bean of the same type. We declare one for **TaskRepository** and one for **TaskManagerProperties** because **TaskController** has constructor dependencies on both. Without these declarations, the context would fail to start because no real implementations are available in the **@WebMvcTest** slice.

The **@WithMockUser(roles = "ADMIN")** annotation from **spring-security-test** injects a synthetic **Authentication** object into the **SecurityContextHolder** for the duration of a single test method. This simulates the effect of a user logging in with HTTP Basic credentials without us actually making a real credentials check. When we omit this annotation, as we do in **createTask\_withoutAuthentication\_returnsUnauthorized**, the Spring Security sees an anonymous principal and enforces the **hasRole("ADMIN")** rule from our **SecurityConfig**, which returns a **401 Unauthorized** response exactly as it would in production.

The **getTaskById\_withInvalidId\_returnsProblemDetail** test deserves particular attention. We configure the mock to return **Optional.empty()** for ID **99**, which causes the **orElseThrow** call inside **getTaskById** to throw a **TaskNotFoundException**. The **GlobalExceptionHandler** we built in Chapter 4 then intercepts this exception and returns a **ProblemDetail** body with the title **"Task Not Found"** and a **404** status. The fact that this exception handler works correctly within a **@WebMvcTest** slice confirms that **@RestControllerAdvice** beans are included in the web-layer context automatically.

### Testing Repository Layer with @DataJpaTest

#### What @DataJpaTest Context Provides?

The **@DataJpaTest** annotation loads only the JPA infrastructure: entity scanning, the **EntityManager**, transaction management, and Spring Data repository proxies. It does not load controllers, security configuration, or any **@Service** or **@Component** beans. By default, it also replaces whatever datasource we have configured in **application-dev.properties** with an in-memory H2 database and wraps each test method inside a transaction that is rolled back when the method ends. This rollback behavior means that data written in one test method does not leak into the next.

The **@DataJpaTest** slice loads a precisely scoped application context that includes only the components necessary to test the JPA data access layer. The Spring Boot scans for **@Entity** classes, configures the **EntityManager** and the transaction manager, and instantiates all Spring Data repository interfaces. Controllers, security configuration, **@Service** beans, **@Component** classes, and **@ConfigurationProperties** records are all excluded. This narrow scope means the context starts faster than a full **@SpringBootTest** context and that failures in the JPA tests are unambiguously caused by the data access layer rather than by some other component.

By default, the **@DataJpaTest** replaces whatever datasource is configured in the active profile with an embedded H2 database and wraps each test method in a transaction that is rolled back after the method completes. The rollback behaviour means that rows inserted during one test method are invisible to the next test method, which eliminates test ordering dependencies. If we need to verify data that persists across transaction boundaries, we can annotate the test class or method to disable automatic rollback and clean up the data manually in an **@AfterEach** method. For the Task Manager repository tests, the default rollback behaviour is exactly what we want.

#### Writing Repository Tests

So now, we will create **TaskRepositoryTest.java** at **/repository** with following

```java
package com.gitforgits.taskmanager.repository;
import com.gitforgits.taskmanager.model.Task;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
@DataJpaTest
class TaskRepositoryTest {
   @Autowired
   private TestEntityManager entityManager;
   @Autowired
   private TaskRepository taskRepository;
   @Test
   void findByStatus_returnsMatchingTasks() {
       entityManager.persist(new Task("Write unit tests", "PENDING"));
       entityManager.persist(new Task("Review pull request", "PENDING"));
       entityManager.persist(new Task("Deploy to staging", "IN_PROGRESS"));
       entityManager.flush();
       List<Task> pendingTasks = taskRepository.findByStatus("PENDING");
       assertThat(pendingTasks).hasSize(2);
       assertThat(pendingTasks).extracting(Task::getTitle)
                               .containsExactlyInAnyOrder(
                                   "Write unit tests",
                                   "Review pull request"
                               );
   }
   @Test
   void findByStatus_withNoMatches_returnsEmptyList() {
       entityManager.persist(new Task("Deploy to staging", "IN_PROGRESS"));
       entityManager.flush();
       List<Task> completedTasks = taskRepository.findByStatus("COMPLETED");
       assertThat(completedTasks).isEmpty();
   }
   @Test
   void save_persistsTaskAndAssignsId() {
       Task saved = taskRepository.save(new Task("New feature", "PENDING"));
       assertThat(saved.getId()).isNotNull();
       assertThat(saved.getTitle()).isEqualTo("New feature");
       assertThat(saved.getStatus()).isEqualTo("PENDING");
   }
}
```

Each test method in **TaskRepositoryTest** follows a structure of arrange, act, and assert. In the arrange phase, we use the **TestEntityManager** to persist task records directly into the in-memory H2 database, bypassing the repository layer entirely. We then call **entityManager.flush()** to ensure that the SQL INSERT statements are executed immediately within the current transaction, making the data visible to the repository query that follows. In the act phase, we call the repository method we want to verify. In the assert phase, we use **AssertJ** fluent assertions to confirm the result. The findByStatus\_returnsMatchingTasks test is the most important of the three because it directly verifies the derived query method we declared in the repository. We persist three tasks with two distinct statuses, call **findByStatus**("PENDING"), and then assert that exactly the two PENDING tasks are returned. The **containsExactlyInAnyOrder** assertion is the right choice here because JPA does not guarantee row ordering when no ORDER BY clause is present. The findByStatus\_withNoMatches\_returnsEmptyList test covers the boundary case where no rows match the filter, confirming that the method returns an empty list rather than null or throwing an exception.

#### Understanding TestEntityManager Usage

The **TestEntityManager** is a test-specific wrapper around the JPA **EntityManager** that Spring provides within a **@DataJpaTest** context. We use it to persist **Task** instances directly into the database, bypassing the repository layer entirely. Calling **entityManager.flush()** after each set of persists ensures that the SQL **INSERT** statements are executed immediately and the data is visible to the subsequent repository query within the same transaction. This approach gives us full control over the database state at the start of each assertion block, making the tests both deterministic and easy to follow.

The **findByStatus\_returnsMatchingTasks** test verifies the derived query method we declared in **TaskRepository** in Chapter 3. We persist three tasks with two distinct statuses, call **findByStatus("PENDING")**, and then use AssertJ's **extracting** assertion to confirm that exactly the two **PENDING** tasks are returned by title, regardless of their order in the result list. The **containsExactlyInAnyOrder** matcher is important here because JPA does not guarantee a specific row ordering when no **ORDER BY** clause is defined.

### Writing Full Integration Test with @SpringBootTest

#### Configuring Full Integration Test Context

With the web and repository layers individually verified, we will now write a full integration test that starts the complete Spring application context, sends a real HTTP request through every layer, and confirms the response from end to end.

So here, we will make **TaskManagerIntegrationTest.java** at **/taskmanager** with following content:

```java
package com.gitforgits.taskmanager;
import com.gitforgits.taskmanager.model.Task;
import com.gitforgits.taskmanager.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("dev")
class TaskManagerIntegrationTest {
   @LocalServerPort
   private int port;
   @Autowired
   private TestRestTemplate restTemplate;
   @Autowired
   private TaskRepository taskRepository;
   @BeforeEach
   void setUp() {
       taskRepository.deleteAll();
       taskRepository.save(new Task("Integration test task", "PENDING"));
   }
   @Test
   void getAllTasks_unauthenticated_returnsOk() {
       ResponseEntity<Task[]> response = restTemplate
           .getForEntity("http://localhost:" + port + "/api/tasks", Task[].class);
       assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
       assertThat(response.getBody()).isNotNull();
       assertThat(response.getBody()).hasSize(1);
       assertThat(response.getBody()[0].getTitle()).isEqualTo("Integration test task");
   }
   @Test
   void createTask_unauthenticated_returnsUnauthorized() {
       Task task = new Task("Unauthorized attempt", "PENDING");
       ResponseEntity<String> response = restTemplate
           .postForEntity("http://localhost:" + port + "/api/tasks", task, String.class);
       assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
   }
   @Test
   void createTask_withAdminCredentials_returnsCreatedTask() {
       Task task = new Task("Authenticated task", "PENDING");
       ResponseEntity<Task> response = restTemplate
           .withBasicAuth("admin", "admin123")
           .postForEntity("http://localhost:" + port + "/api/tasks", task, Task.class);
       assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
       assertThat(response.getBody()).isNotNull();
       assertThat(response.getBody().getTitle()).isEqualTo("Authenticated task");
   }
}
```

The **@SpringBootTest** annotation bootstraps the entire context just as it would be bootstrapped in production, using our real **SecurityConfig**, real **TaskRepository**, and the H2 in-memory database that the dev profile activates.

#### Key Configuration Choices

There are several key configuration choices which I find worth discussing here:

- The **webEnvironment = SpringBootTest.WebEnvironment.RANDOM\_PORT** attribute starts an actual embedded Tomcat server on a randomly selected available port, which the **@LocalServerPort** annotation injects into our **port** field at runtime.

- We use **TestRestTemplate** rather than **MockMvc** in integration tests because **TestRestTemplate** sends real HTTP requests over the network to the running server.

- The **@ActiveProfiles("dev")** annotation activates the dev profile, which configures the H2 in-memory datasource and sets **spring.jpa.hibernate.ddl-auto=create-drop** so the schema is created fresh when the context starts. The **@BeforeEach** method wipes the task table and inserts a single known task before every test method runs. This prevents tests from interfering with each other, since **@SpringBootTest** does not wrap tests in rolled-back transactions the way **@DataJpaTest** does.

The **withBasicAuth("admin", "admin123")** call on **TestRestTemplate** adds an HTTP Basic **Authorization** header to the request, exactly replicating what **curl -u admin:admin123** would do from the terminal. This confirms that our **BCryptPasswordEncoder** and **InMemoryUserDetailsManager** wire together correctly and that the security rules we defined in Chapter 5 behave as expected in the live context.

### Running Full Test Suite

#### Executing Maven Test Goal

At this point, we have five controller tests, three repository tests, and three integration tests in our project. We will now run the complete suite using the Maven wrapper so that Maven discovers and executes all test classes in a single pass.

```java
./mvnw test
```

A test execution summary will then appear, looking similar to the following output:

\[INFO\] ------------------------------------------------------- \[INFO\]  T E S T S \[INFO\] ------------------------------------------------------- \[INFO\] Running com.gitforgits.taskmanager.controller.TaskControllerTest \[INFO\] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 \[INFO\] Running com.gitforgits.taskmanager.repository.TaskRepositoryTest \[INFO\] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 \[INFO\] Running com.gitforgits.taskmanager.TaskManagerIntegrationTest \[INFO\] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 \[INFO\] \[INFO\] Results:

\[INFO\] \[INFO\] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0 \[INFO\] \[INFO\] BUILD SUCCESS A **BUILD SUCCESS** line at the end confirms that all eleven tests passed without failures. If any test fails, Maven will print the failing test name, the assertion error message, and a stack trace to help us identify exactly which assertion did not hold. We can then fix the issue, whether it is a misconfigured mock, a missing **@BeforeEach** reset, or a regression in the production code, and re-run **./mvnw test** until the suite turns green again.

#### Interpreting Test Results

A BUILD SUCCESS line at the bottom of the Maven output is the definitive signal that all tests passed. The summary table above it shows each test class, the count of tests run, the count of failures, the count of errors, and the count of skipped tests. A failure occurs when an assertion does not hold: the expected value and the actual value differ. An error occurs when the test itself throws an unexpected exception, such as a **NullPointerException** or a context loading failure, rather than an assertion error. Skipped tests have been annotated with **@Disabled** and did not execute. When a test fails, Maven prints the failing test method name, the full assertion error message, and a stack trace pointing to the exact line where the assertion failed. For controller tests, the most common failure is a mismatched JSON path: the expression used in **andExpect**(**jsonPath**(...)) does not match the actual JSON structure returned by the endpoint. For repository tests, the most common failure is a stale data issue where **entityManager.flush()** was not called before the repository query. For integration tests, the most common failure is a missing **@BeforeEach** reset that allows data from one test to pollute the next.

### Packaging App as Executable JAR

#### Role of Spring Boot Maven Plugin

The following flow traces the path a Spring Boot application takes from source code on disk to a running server process.

![](figure:22)

##### Fig 6.3: Maven Build Pipeline to Executable JAR

When we run **./mvnw package**, the Maven first compiles all source files and resources, then executes the full test suite, and finally uses the **spring-boot-maven-plugin** to repack the standard JAR output into a "fat JAR": a single archive that embeds all dependency JARs and the embedded Tomcat runtime alongside our compiled classes. This self-contained artifact needs nothing installed on the target machine beyond a JDK.

One important thing to note is the role of the **spring-boot-maven-plugin** in our **pom.xml**. This plugin, which was added automatically when we generated the project, is responsible for the repackaging step that transforms the standard Maven output into the executable fat JAR. Without it, the JAR would contain only our compiled classes and would fail to start because none of the Spring framework libraries would be present.

#### Building Executable JAR

Next, we will now package the application:

```java
./mvnw package -DskipTests
```

Here, the **-DskipTests** flag tells Maven to skip test execution during packaging. We can use this flag here because we have already run and verified the tests in the previous step, and we want to produce the JAR quickly without repeating the test phase.

Once the build completes, the output will look similar to what follows:

\[INFO\] Building jar: /home/user/taskmanager/target/taskmanager-0.0.1-SNAPSHOT.jar \[INFO\] \[INFO\] --- spring-boot-maven-plugin:3.x.x:repackage --- \[INFO\] Replacing main artifact with repackaged archive \[INFO\] \[INFO\] BUILD SUCCESS The artifact at **target/taskmanager-0.0.1-SNAPSHOT.jar** is now a fully self-contained executable. We can copy this single file to any Linux machine with a compatible JDK and run it without installing any web server, application server, or additional configuration.

### Running Executable JAR

#### Launching with java -jar

With the JAR built, we will start the application using the **java -jar** command. We will also pass the profile activation flag so that the dev profile is used and the H2 in-memory database is configured, matching the environment we have used throughout this book.

```java
java -jar target/taskmanager-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

The familiar Spring Boot startup banner will then appear, followed by the context initialization logs:

**.   \_\_\_\_          \_            \_\_ \_ \_ /\\\\ / \_\_\_'\_ \_\_ \_ \_(\_)\_ \_\_  \_\_ \_ \\ \\ \\ \\ ( ( )\\\_\_\_ | '\_ | '\_| | '\_ \\/ \_\` | \\ \\ \\ \\ \\\\/  \_\_\_)| |\_)| | | | | || (\_| |  ) ) ) ) '  |\_\_\_\_| .\_\_|\_| |\_|\_| |\_\\\_\_, | / / / / =========|\_|==============|\_\_\_/=/\_/\_/\_/ :: Spring Boot ::               (v4.0.x)**

INFO  com.gitforgits.taskmanager.TaskmanagerApplication - Starting TaskmanagerApplication INFO  com.gitforgits.taskmanager.TaskmanagerApplication - The following profiles are active: dev INFO  o.s.b.w.embedded.tomcat.TomcatWebServer - Tomcat started on port 8080 INFO  com.gitforgits.taskmanager.TaskmanagerApplication - Started TaskmanagerApplication in


#### Confirming Application Response

After the application is running, we can send a request to confirm that it responds correctly:

```java
curl http://localhost:8080/api/tasks
```

The output will then show the seeded task list that the **DataInitializer** populated at startup: \[

{"id":2,"title":"Build first REST endpoint","status":"IN\_PROGRESS"}, {"id":3,"title":"Integrate Spring Data JPA","status":"PENDING"} \] This response confirms that the entire stack, from the embedded Tomcat server through the security filter chain, the controller layer, the JPA repository, and the H2 in-memory database, is functioning correctly inside the packaged JAR with no external dependencies.

To stop the running process, we can simply press **Ctrl+C** to stop it.

### What Build Produces?

#### Fat JAR Structure

It is worth pausing to understand the structure of the JAR that **./mvnw package** produces, because this structure is what makes Spring Boot applications so portable. Unlike a traditional Java archive that contains only compiled class files, the Spring Boot fat JAR contains three distinct layers: our compiled application classes under **BOOT-INF/classes**, all dependency JARs including the Spring Framework, Hibernate, and Jackson under **BOOT-INF/lib**, and the embedded Tomcat server itself. At the very root of the archive sits a small launcher class that Spring Boot provides, which is what **java -jar** invokes when we start the application.

The **spring-boot-maven-plugin** transforms the standard Maven output JAR into what is commonly called a fat JAR or **uber-JAR**. A standard Maven JAR contains only the compiled classes from our project. A fat JAR additionally embeds all dependency JARs inside a BOOT-INF/lib directory and places a small Spring Boot launcher at the root of the archive. The **MANIFEST.MF** file inside the fat JAR sets the Main-Class to **org.springframework.boot.loader.JarLauncher** rather than to our application class. When the JVM runs the jar, it invokes **JarLauncher**, which sets up a special classloader that can read classes from the nested JARs inside BOOT-INF/lib and then starts our application class.

This structure makes the fat JAR fully self-contained. The only external dependency is a JDK 21 installation on the target machine. There is no application server to install, no classpath to configure, and no external dependency to resolve at startup time. We copy the single file to any Linux server and start it with **java -jar**. The embedded Tomcat server, the Spring Framework libraries, the Hibernate JARs, the Jackson library, and all their transitive dependencies travel inside the same archive. This portability is one of the features that made Spring Boot the standard choice for containerised microservice deployments.

#### Inspecting Archive Contents

We can inspect this layout by running the following against the built artifact:

```java
jar tf target/taskmanager-0.0.1-SNAPSHOT.jar | head -30
```

The JAR's internal directory structure will then appear:

META-INF/ META-INF/MANIFEST.MF BOOT-INF/ BOOT-INF/classes/ BOOT-INF/classes/com/gitforgits/taskmanager/TaskmanagerApplication.class BOOT-INF/lib/ BOOT-INF/lib/spring-boot-4.0.x.jar BOOT-INF/lib/spring-webmvc-7.0.x.jar BOOT-INF/lib/tomcat-embed-core-11.x.jar BOOT-INF/lib/hibernate-core-7.x.jar ...

This structure reveals why the packaged application is fully self-contained. All production dependencies are bundled inside **BOOT-INF/lib**, and our own compiled classes sit alongside them in **BOOT-INF/classes**. When we deploy this artifact to a Linux server running Java 21, the application starts with a single **java -jar** command and no additional classpath configuration.

### Checking Test Coverage

#### Generating Surefire Report

As a final step, we can ask Maven to generate a simple test report without any additional plugins, because **spring-boot-starter-test** includes Surefire integration by default. Running the following will re-execute the tests and emit a per-class summary under **target/surefire-reports**.

We can generate the test report:

```java
./mvnw test surefire-report:report-only
```

The output will then confirm where the HTML report is written:

\[INFO\] Generating report to: target/site/surefire-report.html \[INFO\] BUILD SUCCESS

#### Reading HTML Report

We can open **target/site/surefire-report.html** in a browser to see a table showing each test class, the number of tests run, and the number of failures. At this stage, all eleven tests should pass with zero failures and zero errors, giving us high confidence that the controller authorization rules, the derived repository query, and the full-stack request lifecycle all behave exactly as designed.

The **surefire-report.html** file presents the test results as a table with one row per test class. Each row shows the number of tests in that class, the number of failures, the number of errors, the number of skipped tests, the overall success rate as a percentage, and the total time spent executing that class. At this stage in the Task Manager project, all eleven tests should appear with a zero failure count, a zero error count, and a 100% success rate.

The time column in the report is useful for identifying tests that run significantly slower than their peers. A **@SpringBootTest** integration test class typically takes several seconds longer than a **@WebMvcTest** or **@DataJpaTest** class because it starts the full application context including the embedded Tomcat server. If a particular test class is taking unexpectedly long, it may indicate a missing **@BeforeEach** cleanup that forces the JPA layer to process a large data set, or a **@SpringBootTest** that is starting unnecessarily when a lighter-weight slice would suffice. The time data in the report guides these optimisation decisions as the test suite grows. Throughout this chapter, we placed a controller test class, a repository test class, and an integration test class at the appropriate locations under **src/test**. Each class targets a different layer of the application, and together they form a practical testing baseline that can grow as the application grows. We also packaged the entire application as an executable fat JAR and confirmed that it starts correctly and responds to requests when launched with **java -jar**.

[^2]: .341 seconds

# CHAPTER 7 TROUBLESHOOTING SPRING BOOT 4.0

Even the most carefully written application hits unexpected errors during development. A misconfigured property prefix causes the entire context to fail at startup. A security rule returns a **403** when we expected a **401**. A test that passes in isolation fails the moment we add a second test method to the class. For a beginner working through a new framework, these moments can be deeply frustrating, especially when the error message itself seems to point in the wrong direction. In this chapter, we will walk through the most common issues you will encounter while building the Task Manager API across the previous six chapters and show exactly how to diagnose and resolve each one.

Our approach in this chapter is deliberately practical. Rather than discussing error categories in the abstract, we will present each issue as a specific symptom, show the exact error message or behavior that indicates the problem, explain why it occurs, and then apply a concrete fix. We will also introduce a general debugging technique at the end that applies to virtually any Spring Boot startup failure, regardless of the specific cause. By the end of this chapter, you can have both a reference they can return to when something breaks and a mental model for reading Spring Boot error output confidently.

### Problems during Project Setup and Startup

The mindmap shown below organizes every issue we will be covering in this chapter category-wise.

![](figure:23)

##### Fig 7.1: Category-wise Common Issues

We will work through each branch in turn, starting with the setup and startup problems that you may encounter earliest in the book and progressing through configuration, persistence, security, and finally testing issues. Each fix builds on the understanding that the previous fix established, so reading the sections in order is worthwhile even if the immediate problem falls into a later category.

#### ./mvnw: Permission denied

This is one of the very first errors a reader can encounter, typically right after generating the project and trying to run it. The full message looks like the following:

```java
bash: ./mvnw: Permission denied
```

The Maven wrapper script **mvnw** is a plain shell script, and on Linux it must be marked as executable before the shell will run it. When a project is unzipped from **start.spring.io** or cloned from a repository without preserving file permissions, the executable bit is often missing.

We can fix this by granting execute permission to the script file directly:

```java
chmod +x mvnw
```

After running this command, the **./mvnw spring-boot:run** will work normally for all subsequent invocations.

We never need to repeat this step for the same project directory.

#### Web server failed to start. Port 8080 was already in use.

This error appears when another process is already listening on port 8080 and Spring Boot cannot bind its embedded Tomcat server to the same address. The full startup output will contain lines similar to the following:

\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\* APPLICATION FAILED TO START \*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\* Description:

Web server failed to start. Port 8080 was already in use.

Action:

Identify and stop the process that is listening on port 8080 or configure this application to listen on another port.

So here, we will first try to identify which process holds the port and then choose how to resolve the conflict. We can find the offending process with:

```java
lsof -i :8080
```

The output will look like this:

COMMAND   PID  USER   FD   TYPE DEVICE SIZE/OFF NODE NAME java     3821  user   52u  IPv6  87431      0t0  TCP \*:8080 (LISTEN) Now here, we have two options at this point. The simpler option is to stop the conflicting process using **kill -9 3821**, replacing **3821** with the **PID** value shown in the output. The alternative option, which is useful when we intentionally want both processes running, is to change the port our application uses.

We can also open **application.properties** and add or change the **server.port** property to an available port such as **9191**.

#### Java Version Mismatch

The Spring Boot 4.0 requires Java 21 or later. If the active JDK on the system is older, the Maven will fail during compilation with an error similar to the following:

```java
[ERROR] Source option 21 is not supported. Use --release 21 or later.
```

Here, we can check the currently active Java version with:

```java
java -version
```

The installed version will then appear in the output. If the output shows a version below 21, we will need to install a compatible JDK.

```java
sudo apt install openjdk-21-jdk
```

After installation, we can verify the active version again with **java -version** and confirm that it now reads **openjdk version "21"** or later before re-running **./mvnw spring-boot:run**.

### Problems with Configuration and Properties

#### Binding to target com.gitforgits.taskmanager.config.TaskManagerProperties failed

This error appears during startup when the Spring Boot cannot map properties from **application.properties** to the **TaskManagerProperties** record we defined in Chapter 2.

A typical failure message reads as follows:

\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\* APPLICATION FAILED TO START \*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\*\* Description:

Binding to target com.gitforgits.taskmanager.config.TaskManagerProperties failed:

Property: taskmanager.api-version Value: "v1" Reason: Failed to convert from type \[java.lang.String\] to type \[java.lang.String\] The most common cause is a mismatch between the **prefix** attribute in the **@ConfigurationProperties** annotation and the key prefix actually present in the properties file. If the annotation reads **@ConfigurationProperties(prefix = "taskmanager")** but the file contains keys prefixed with **taskmanager**, the Spring Boot will not find any matching entries.

We can open **TaskManagerProperties.java** and confirm that the prefix reads **"taskmanager"** exactly, then open **application.properties** and confirm that every key begins with **taskmanager.** and not any variation such as **task-manager.** or **task\_manager**. The Spring Boot's relaxed binding does handle some variations automatically, but the prefix itself must match the annotation value exactly.

#### ConstraintViolationException on Startup

When we added **@Validated** and Jakarta Validation annotations such as **@NotBlank** and **@Min** to **TaskManagerProperties** in Chapter 2, we enabled startup-time validation of those properties.

If any property is missing from **application.properties** or is set to an invalid value, the application will refuse to start and print a message similar to this:

Binding to target TaskManagerProperties failed:

Property: taskmanager.defaultStatus Value: ""

Reason: must not be blank So here, we can open **application.properties** and confirm that all three required properties are present with non-empty values:

```java
taskmanager.api-version=v1
taskmanager.max-tasks=100
taskmanager.default-status=PENDING
```

Now here, a common mistake is commenting out one of these lines during testing and forgetting to restore it. Another common mistake is setting **taskmanager.max-tasks** to **0**, which violates the **@Min(1)** constraint. If we restore a valid positive integer for **max-tasks** and a non-blank string for both **apiversion** and **default-status,** then it will resolve the validation failure immediately.

#### Profile not Activating

When we run the application without specifying a profile, the default profile loads **application.properties** alone, which means neither the H2 datasource configuration from **application-dev.properties** nor the **PostgreSQL** configuration from **application-prod.properties** is active. If we attempt to run the application in this state, the Spring Boot will fail with a datasource autoconfiguration error because it cannot find a valid database URL.

The startup log will contain a line such as the following:

```java
Failed to configure a DataSource: 'url' attribute is not specified
```

We will always activate a named profile explicitly when starting the application. When using the Maven wrapper, we can pass the profile as a system property:

```java
./mvnw spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=dev
```

Alternatively, when running the packaged JAR, we can pass it as a command-line argument as we did in Chapter 6:

```java
java -jar target/taskmanager-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

### Problems with Data and Persistence

#### java.lang.IllegalArgumentException: Not managed type: class Task

This error means that Hibernate has scanned the classpath but cannot find the **Task** class registered as a JPA entity. The root cause is almost always a missing **@Entity** annotation or the class being placed in a package that falls outside the component scan range. We will open **Task.java** and confirm that the class declaration is preceded by both **@Entity** and **@Table(name = "tasks")**. We will also confirm that the file lives under **com.gitforgits.taskmanager.model**, which is a sub-package of the main application class's package and is therefore included in the default scan.

At startup, Hibernate raises this exception when it cannot find the entity class in its internal managed-type registry. The registry is built at startup by scanning packages for classes annotated with @Entity. If the Task class is missing the @Entity annotation, Hibernate skips it during the scan and the registry has no entry for it. When a repository method later tries to generate a query against the Task type, Hibernate cannot match it to a known table and throws this exception. We should open **Task.java**, confirm that the class declaration is preceded by **@Entity** and **@Table(name = "tasks")**, and confirm that the **@Entity** import reads jakarta.persistence.Entity rather than the old javax.persistence.Entity.

The second cause is a package placement issue. The Spring Boot component scan starts from the package of the class annotated with **@SpringBootApplication** and covers all sub-packages. Our main class lives in **com.gitforgits**.taskmanager, so every sub-package of that path is included in the scan. If **Task.java** were moved to a package outside that hierarchy, Hibernate would not find it during the entity scan. We should confirm that **Task.java** lives at **/taskmanager/model/**. After correcting either the missing annotation or the package placement, a clean rebuild with ./mvnw clean spring-boot:run resolves the exception immediately.

#### H2 Console Returns 404

After enabling the H2 console in Chapter 3 via **spring.h2.console.enabled=true** in **application-dev.properties**, some of you may find that navigating to **http://localhost:8080/h2-console** returns a **404 Not Found** response. This typically has one of two causes. The first is that the dev profile is not active, so the H2 console property is never loaded. We can confirm the active profile by looking at the startup log for the line **The following profiles are active: dev**. The second cause is that Spring Security from Chapter 5 blocks the H2 console path because it is not included in the **permitAll()** rules. We will open **SecurityConfig.java** and add **"/h2-console/\*\*"** to the list of permitted paths, and we will also permit **X-Frame-Options** override because the H2 console uses frames:

```java
.authorizeHttpRequests(auth -> auth
   .requestMatchers("/h2-console/**").permitAll()
   .requestMatchers(HttpMethod.GET, "/api/tasks/**",
       "/actuator/health", "/actuator/info").permitAll()
   .anyRequest().hasRole("ADMIN")
)
.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
.csrf(csrf -> csrf
   .ignoringRequestMatchers("/h2-console/**")
   .disable()
)
```

After applying these changes, restarting the application with the dev profile active will make the H2 console accessible at **http://localhost:8080/h2-console** with the JDBC URL **jdbc:h2:mem:taskdb**.

#### Schema-validation: missing table [tasks] on Startup

This error occurs when the **spring.jpa.hibernate.ddl-auto** property is set to **validate** but the **tasks** table does not exist in the database. This is the expected setting for the production profile where **PostgreSQL** is the datasource, but it will fail if the database has never been initialized or if the table was dropped. In the development environment, this error suggests that the dev profile is not active and the application is reading **application-prod.properties** instead. We will confirm which profile is active from the startup log and switch to the dev profile if needed. In a production scenario, we would run the schema creation SQL manually or use a migration tool such as Flyway before starting the application with **ddl-auto=validate**.

This error occurs when the production profile is active and the tasks table does not yet exist in the target database. The **spring.jpa.hibernate.ddl-auto=validate** setting in application-**prod.properties** instructs Hibernate to compare the entity definitions against the live schema without making any structural changes. If the schema is empty or stale, Hibernate reports every missing table and column as an error and the application refuses to start. This is the correct and safe behaviour for a production configuration: Hibernate should never silently alter a live database.

The standard resolution in a production environment is to apply schema changes through a dedicated migration tool such as Flyway or Liquibase rather than through Hibernate. These tools maintain a versioned set of SQL scripts, apply them in order on each startup, and record which scripts have already been applied so they are never executed twice. For a development machine that is testing the production profile locally against a fresh **PostgreSQL** instance, the fastest resolution is to run the schema creation SQL manually before starting the application with the prod profile. The SQL can be obtained by temporarily setting **spring.jpa.hibernate.ddl-auto=create** in a local override file and capturing the CREATE TABLE statement from the startup log.

### Problems with Security

#### curl Returns 403 Instead of Expected 401

The sequence diagram in the following clarifies a distinction that frequently confuses beginners.

![](figure:24)

##### Fig 7.2: 401 vs 403 Decision Flow in Spring Security

A **401 Unauthorized** response means that no credentials were provided at all, or that the provided credentials could not be verified. A **403 Forbidden** response means that the credentials were valid and the user was recognized, but that user lacks the required role to access the endpoint. If a **curl** command with valid credentials returns **403**, the most likely cause is that the user was created with a different role name than what the authorization rule checks for. We will open **SecurityConfig.java** and confirm that the user is created with **.roles("ADMIN")** and that the authorization rule reads **.hasRole("ADMIN")**. The two strings must match exactly, and we should not prefix the role name with **ROLE\_** in the **roles()** call because Spring Security adds that prefix automatically.

A 401 Unauthorized response means the request carried no credentials or credentials that could not be verified. A 403 Forbidden response means the credentials were accepted and the user was authenticated, but that user lacks the role required to access the endpoint. When we receive 403 from a curl command that should return 401, it indicates that authentication succeeded but authorisation failed. The most common cause is a role name mismatch: the user was created with a different role than the one checked by the authorization rule.

We should open **SecurityConfig.java** and examine two places. First, the **userDetailsService** bean: the roles() call should read .roles("ADMIN"). Second, the authorization rule: the **hasRole**() call should read .**hasRole**("ADMIN"). Both strings must match exactly. It is also worth knowing that Spring Security stores roles with a ROLE\_ prefix internally. The roles() method on the user builder adds this prefix automatically, and **hasRole()** checks for it automatically, so we should never write ROLE\_ADMIN in either place. If we write .roles("ROLE\_ADMIN") or .**hasRole**("ROLE\_ADMIN"), the internal prefix is doubled to ROLE\_ROLE\_ADMIN, and no credential check will ever succeed.

#### Every Endpoint Returns 401, Including GET /api/tasks

This situation arises when the **permitAll()** rule in **SecurityConfig** is configured incorrectly, causing Spring Security to demand authentication even for endpoints that should be publicly accessible.

A typical misconfiguration looks like the following:

```java
// Incorrect — missing HttpMethod filter
.requestMatchers("/api/tasks/**").hasRole("ADMIN")
.anyRequest().permitAll()
```

Within the rule we built in Chapter 5, we used requestMatchers(HttpMethod.GET, "/api/tasks/\*\*") to permit only GET requests to task endpoints without authentication. If the HttpMethod.GET argument is omitted, the rule matches all HTTP methods, effectively granting public access to POST, PUT, and DELETE as well. Conversely, if the permitAll() and hasRole() rules are swapped so that the more restrictive rule appears last, the Spring Security evaluates them in declaration order and the permissive rule never fires.

We can open SecurityConfig.java and confirm that the permitAll() matchers appear before anyRequest().hasRole("ADMIN"), because Spring Security applies the first matching rule and stops evaluating.

#### Actuator Endpoints Return 401 After Adding Security

After we added **SecurityConfig** in Chapter 5, the **/actuator/health** and **/actuator/info** endpoints were explicitly included in the **permitAll()** list. If a reader accidentally omits those paths, the endpoints will return **401** rather than the metric data. We will confirm that the **permitAll()** matcher in **SecurityConfig.java** includes all three public paths:

```java
.requestMatchers(HttpMethod.GET, "/api/tasks/**",
                "/actuator/health",
                "/actuator/info").permitAll()
```

Additionally, if the Actuator endpoints were not exposed in **application-dev.properties**, they will return **404** regardless of security configuration.

### Problems with Testing

#### @WebMvcTest Context Fails to Load

A **@WebMvcTest** context failure almost always means that a required bean is missing from the test context. The error message typically reads:

NoSuchBeanDefinitionException: No qualifying bean of type 'com.gitforgits.taskmanager.repository.TaskRepository' available This means that the test class is missing a **@MockitoBean** declaration for **TaskRepository**. In a **@WebMvcTest** slice, **TaskController** is loaded, but **TaskRepository** is not because repository beans are part of the JPA layer, not the web layer. Every bean that **TaskController**'s constructor declares as a parameter must be provided as a **@MockitoBean** in the test class.

We can open **TaskControllerTest.java** and confirm that both **@MockitoBean private TaskRepository taskRepository** and **@MockitoBean private TaskManagerProperties taskManagerProperties** are present as fields.

#### @DataJpaTest Fails with H2 dialect not configured

This error appears when the **@DataJpaTest** slice picks up the production datasource configuration instead of replacing it with H2. The most common cause is that a custom **@Configuration** class in the main source tree explicitly declares a **DataSource** bean, which prevents **@DataJpaTest** from applying its built-in H2 replacement. In our Task Manager API we did not declare a custom **DataSource** bean, so this issue would only appear if a reader adds one independently. The fix is to annotate any such custom **DataSource** bean with **@Profile("prod")** so that it is only activated during the production profile and is invisible to the test context.

This error surfaces when a custom **DataSource** bean defined in the main source tree prevents **@DataJpaTest** from substituting its built-in H2 database. The **@DataJpaTest** annotation is designed to detect and replace the application configured datasource with an embedded H2 instance. It does this by excluding **@Configuration** classes that declare a **DataSource** bean. However, if a custom **@Configuration** class is not excluded for some reason, its **DataSource** bean takes precedence and **@DataJpaTest** tries to connect to the real database, which is unavailable in the test environment.

The fix is to annotate any custom **DataSource** configuration class or bean with @Profile("prod") so that it is only active when the prod profile is enabled. Our Task Manager API does not declare a custom **DataSource** bean, so this issue would appear only if a reader adds one independently.

#### Integration Tests Fail with Address Already in Use

The **@SpringBootTest(webEnvironment = RANDOM\_PORT)** annotation selects a random available port on each test run. However, if two integration test classes run concurrently and both attempt to bind a port simultaneously, or if a previous test run left a server process alive, the random port may still be in use. The simplest resolution is to confirm that no prior **java -jar** or **./mvnw spring-boot:run** process is still running in another shell. We can check this with:

```java
ps aux | grep java
```

The output will then list all running Java processes. If a Spring Boot process appears, we can stop it with **kill -9 \<PID>** before re-running the test suite. The **RANDOM\_PORT** setting will then select a free port and the integration tests will start cleanly.

### Universal Debugging Technique

#### Enabling DEBUG-Level Logging

When a startup failure produces an error message that does not clearly identify the root cause, the fastest way to surface more information is to temporarily enable **DEBUG**-level logging for the Spring Framework. We will add the following line to **application.properties**:

```java
logging.level.org.springframework=DEBUG
```

After restarting the application, the Spring Boot will print detailed bean creation logs, auto-configuration condition evaluations, and security filter registration output. This output can be overwhelming at first, but it narrows the scope of the problem considerably because we can search the log for the class name mentioned in the error and find the exact point where something went wrong.

#### Restoring Normal Log Levels

Once the issue is resolved, we will remove this line or set it back to **INFO** to keep the normal startup log clean:

Once we have identified and resolved the issue using the DEBUG output, we should restore the log level to INFO before committing any code. The DEBUG level for **org.springframework** prints an extremely large volume of output during every startup, including bean creation events, condition evaluation decisions, and auto-configuration reports. Leaving this level active in **application.properties** means every developer on the team and every CI build run will produce several hundred extra log lines per startup, which makes it harder to spot the lines that actually matter.

The cleanest long-term strategy is to keep the base **application.properties** file at INFO level and to configure DEBUG level only in application-**dev.properties** for our own package, as we already do with **logging.level.com.gitforgits=DEBUG**. This gives us detailed logging for our own application code during development without flooding the output with Spring framework internals. When we need the deeper Spring DEBUG output for a specific diagnosis, we add it temporarily and remove it once the problem is resolved.

```java
logging.level.org.springframework=INFO
```

#### Targeting Specific Package Logs

For issues specific to our own application code, we can target only our package instead of the entire Spring namespace:

```java
logging.level.com.gitforgits=DEBUG
```

This approach is already configured in **application-dev.properties** from Chapter 2, so when the dev profile is active, our application classes already log at **DEBUG** level. This setting makes it straightforward to trace request handling, repository query generation, and security decisions as they happen in real time during a development session.

### Reading Spring Boot Stack Trace Effectively

#### Navigating Past Internal Frames

A Spring Boot startup failure always produces a stack trace that can look overwhelming, but the most useful information is almost never at the top. The top frames typically show Spring's internal bootstrapping code rather than the actual cause. We will always scroll past the first block of internal Spring frames and look for one of two markers: a line that begins with **Caused by:**, which identifies the underlying exception, or a line that references a class in our own **com.gitforgits.taskmanager** package, which pinpoints the application code that triggered the failure.

A Spring Boot stack trace produced by a startup failure typically begins with ten to thirty frames inside Spring own bootstrapping code before reaching anything related to our application or the actual cause of the failure. The practice of scrolling past these frames directly to the first Caused by: block saves considerable time, particularly when the trace spans several hundred lines.

Most IDE log viewers provide a fold or collapse feature for stack trace frames that originate from libraries outside the current project. IntelliJ IDEA, for instance, grays out library frames and offers a link to fold them into a single collapsed line, leaving only the frames from our own code visible. When we use this feature, a startup failure that produces a two-hundred-line trace may collapse to five visible frames, with the Caused by: exception clearly visible without any scrolling. Learning to use this feature early is one of the habits that distinguishes a developer who diagnoses Spring Boot failures quickly from one who spends minutes reading frames that carry no diagnostic value.

#### Recognising Caused By Block Pattern

As an example, a binding failure from a missing property will show **Caused by: org.springframework.boot.context.properties.bind.BindException** followed by the specific property name and value that failed to bind. A missing bean will show **Caused by: org.springframework.beans.factory.NoSuchBeanDefinitionException** followed by the bean type that was requested but not found. In both cases, the **Caused by:** line and the two or three lines immediately below it contains enough information to identify and fix the problem without reading the rest of the trace.

The Caused by: line in a stack trace introduces the underlying exception that triggered the chain of failures above it. The Spring Boot startup failures almost always follow the same pattern: the outermost exception is a broad wrapper such as **ApplicationContextException** or **BeanCreationException**, and the meaningful information is two or three Caused by: levels deep. A binding failure shows Caused by: **BindException** followed by the property name and the violated constraint. A missing bean shows Caused by: **NoSuchBeanDefinitionException** followed by the bean type that was requested. We can search the log output for the string 'Caused by:' directly using the terminal command grep 'Caused by:' to extract just those lines from a long log file. Each Caused by: line and the two or three lines immediately below it typically contain enough information to identify the fix: the class name in the exception type narrows the category of problem, and the message text identifies the specific property, bean, or class that triggered the failure. Once we identify the innermost Caused by: block, we can search for that class name in the Spring Boot documentation or in the relevant chapter of this book to find the standard resolution. This chapter covered every common failure mode a reader is likely to encounter across the six preceding chapters, from a missing executable bit on **mvnw** all the way through **@WebMvcTest** context wiring errors and integration test port conflicts. The troubleshooting map in Figure 7.1 and the **401** vs **403** decision flow in Figure 7.2 provide quick visual references to return to whenever an unexpected status code or startup failure appears. After going through and strictly following all the examples and the methods across all the chapters, I can confidently say that the Task Manager API is fully built, tested, secured, monitored, and packaged, and you can now have the diagnostic tools to handle whatever Spring Boot throws at them next.

## Epilogue

Once you'd run that final java -jar command and watched the Spring Boot banner scroll past your cursor, you could say that something more than a JAR file was up and running. Well, it all started with a certain mindset. In the seven chapters, we didn't just learn a set of annotations or memorise a configuration syntax. We built a complete, production-shaped application from a blank project file to a secured, tested and deployable artifact. We added a persistence layer and let Hibernate generate SQL for us. We came up with some security rules and then deliberately triggered some authorisation failures to confirm they worked. We wrote tests at three different layers and saw how each part of the testing toolkit shows a different aspect of how the application behaves. We put the whole thing into a single file and ran it with one command on a plain Linux machine. What you'll get out of this book is more than just a sample project. The important thing is that you get a reference point and a working application that you can apply directly to your next Spring Boot project. The @ConfigurationProperties record, the GlobalExceptionHandler, the SecurityFilterChain bean, the @DataJpaTest class: all of these work well. You'll find them in every professional Spring Boot codebase you come across, with a few tweaks here and there.

Just to flag, this book wasn't meant to be the ultimate guide to Spring Boot 4.0. It was meant to be the first clear word. There's loads of surface area on the framework, with reactive programming with WebFlux, distributed tracing, cloud-native deployment with containers, messaging integrations, and much more. None of those topics are in this book, not because they're unimportant, but because they build on exactly the foundation we laid here. The patterns you worked on in these seven chapters are the foundation for all of them.

So it's up to you next. Here's what you'll need to do. Open up the Task Manager API and add a PUT endpoint so you can update an existing task. Then, introduce a @Service layer to separate the business logic from the controller. After that, replace H2 with a real PostgreSQL instance running in Docker. Finally, add a Flyway migration script to manage schema changes safely. Each one will raise a new question, and answering that question will teach you something no book could. That's how you learn frameworks, not by reading to the end but by going further.

The red text in your terminal isn't a wall anymore. It's just a door. I'm sure you know how to read it by now, what to search for, and where the answer is likely to be.

With this, I conclude our journey here, and just wanted to say a very big thank you for learning with me.

**Kit Harrington**
