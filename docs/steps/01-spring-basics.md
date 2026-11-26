# Step 1: Spring basics (course module 1)

## What we built
A Spring Boot app with one feature: a simulated bank. It approves, declines, or gives no
definite answer, depending on the amount.

## Review in this order
All Java paths are under `src/main/java/io/github/shreeharinadig/payforge/`.

| # | File | What to notice |
|---|---|---|
| 1 | `pom.xml` | Parent, starters, Java version |
| 2 | `PayForgeApplication.java` | Where the app starts |
| 3 | `bank/BankGateway.java` | The interface |
| 4 | `bank/BankChargeRequest.java`, `bank/BankResponse.java` | Records and input checks |
| 5 | `bank/BankSimulatorProperties.java`, `application.yml` (in `src/main/resources`) | Typed settings |
| 6 | `bank/SimulatedBankGateway.java` | The bean and constructor injection |
| 7 | The two test classes in `src/test/java` | Unit test compared with a Spring test |

## Concepts

**Maven.** `pom.xml` lists what the project needs. The parent chooses compatible versions.
The wrapper (`mvnw.cmd`) runs a fixed Maven version for anyone who clones the project.

**Starter.** One dependency that brings a related set of libraries.

**Bean.** An object that Spring creates and manages. The container holding beans is the
*application context*.

**Component scanning.** Spring looks in the main class's package and below for annotations
such as `@Component`.

**Dependency injection.** A class states what it needs and receives it from outside.
`SimulatedBankGateway` needs settings, so its constructor asks for them. With one constructor,
`@Autowired` is not required.

**Why constructor injection?** The dependency is visible, can be `final`, and tests can
create the class without Spring.

**Why an interface?** Code that charges money will ask for a `BankGateway`. We can change the
implementation without changing that code. If we add a second implementation bean, Spring will
need to be told which to use (`@Primary`, `@Qualifier` or a condition).

**Auto-configuration.** Because the web starter is on the classpath, Spring Boot sets up an
embedded Tomcat server and Spring MVC. We wrote no server setup code.

**Typed configuration.** `payforge.bank.decline-above-minor` in YAML fills `declineAboveMinor`.
`@DefaultValue` applies when the setting is missing.

## Bank rules (default settings)
| Amount in paise | Result |
|---|---|
| exactly 99999 | UNKNOWN |
| above 10000000 | DECLINED |
| any other positive amount | APPROVED |
| zero or negative | rejected with an exception |

UNKNOWN exists because a timeout is not a failure: the bank may have taken the money.

## Verification (2026-11-26)
- 6 tests passed: 4 unit tests and 2 Spring context tests.
- The packaged app started and `/actuator/health` returned `UP`, using the socket-folder
  setting described in the README. Without it, startup failed in the development terminal.
- The tests do not start a real web server, which is why they did not catch that failure.

## Experiments to try
1. Change `decline-above-minor` to `500` and run the tests. Which fail, and why do the others pass?
2. Remove `@Component` from `SimulatedBankGateway` and run the tests. Read the error.
3. Start with `--debug` and find why the web server was auto-configured.

Undo experiments 1 and 2 afterwards.

## Interview questions
**What is dependency injection?** A class receives its dependencies instead of creating them.

**Why prefer constructor injection?** Required dependencies are explicit, fields can be `final`,
and testing is simple.

**What does `@SpringBootApplication` do?** It combines configuration, auto-configuration and
component scanning.

**Are beans singletons?** By default there is one instance per bean definition in each
application context. Other scopes exist. A singleton bean is not automatically thread-safe.

## Blog idea
"Why don't we write `new SimulatedBankGateway()` everywhere?" Use the bank interface and the
two test styles as the example.

## Not covered yet
Bean lifecycle callbacks, other bean scopes and choosing between several implementations.
Check these against your course lessons.
