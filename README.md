# PayForge

A payment gateway **simulator** built with Spring Boot. Pretend money and test data only.
It does not connect to real banks and is not for real payments.



## Status

**Stage 1, step 2 of 5.** Simulated bank and a merchant API. Merchants are held in memory, so they are
lost when the app stops. There is no login yet, and there are no payment APIs.

## Requirements

- JDK 21 or newer (developed on JDK 22, compiled for Java 21)
- No database or Docker needed yet

## Run (PowerShell)

Run the tests:

```powershell
.\mvnw.cmd test
```

Start the app:

```powershell
.\mvnw.cmd spring-boot:run
```

Then open http://localhost:8080/actuator/health. Expect the status `UP`.

### If startup fails with "Unable to establish loopback connection"

This happened on the development machine in one terminal environment. Giving Java a different
folder for its internal sockets fixed it. Create a short folder such as `C:\Temp`, then run:

```powershell
$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=C:\Temp"
```

and start the app again. The setting lasts only for that terminal window.
The fix was verified with `java -jar` and a different folder, not with this exact command.

## Documents

- [Requirements](docs/REQUIREMENTS.md)
- [Design](docs/DESIGN.md)
- [Roadmap](docs/ROADMAP.md)
- [Step 1: Spring basics](docs/steps/01-spring-basics.md)
- [Step 2: Web layer](docs/steps/02-web-layer.md)
