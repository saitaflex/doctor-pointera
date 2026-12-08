# UML model (StarUML)

Open `DoctorPointera.mdj` in StarUML (version 7 or later). It holds eight diagrams, exported here as PNG:

| # | Diagram | File |
|---|---|---|
| 1 | Use case | `01-use-case-diagram.png` |
| 2 | Class diagram (domain model, JPA entities) | `02-class-diagram-domain-model.png` |
| 3 | Class diagram (server integration: adapter and connectors) | `03-class-diagram-server-integration-adapter-and-connectors.png` |
| 4 | Sequence: book an appointment | `04-sequence-diagram-book-an-appointment.png` |
| 5 | Sequence: log in | `05-sequence-diagram-log-in.png` |
| 6 | Sequence: AI booking assistant | `06-sequence-diagram-ai-booking-assistant.png` |
| 7 | State machine: appointment | `07-state-machine-diagram-appointment.png` |
| 8 | Deployment: 3-tier Client/Server | `08-deployment-diagram-3-tier-client-server.png` |

`build_mdj.py` regenerates the model from the code's classes. To re-export the images:

```
python build_mdj.py DoctorPointera.mdj
"C:\Program Files\StarUML\StarUML.exe" image DoctorPointera.mdj -f png -o "<%=element.name%>.png"
```
