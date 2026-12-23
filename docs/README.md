# Duedesk documentation

The docs follow the [Diátaxis](https://diataxis.fr/) framework: pick the quadrant that matches
what you need right now.

| | Learning | Working |
| --- | --- | --- |
| **Practical** | **Tutorial** — [Your first ten minutes with Duedesk](TUTORIAL.md): run the demo and follow one ticket from raised to resolved. | **How-to guides** — [HOW-TO.md](HOW-TO.md): change opening hours, add a holiday, add an agent, reset the demo, run the end-to-end test, regenerate the API spec and diagrams. |
| **Theoretical** | **Explanation** — [Architecture](ARCHITECTURE.md) (C4 diagrams, the SLA model, flows, cross-cutting concerns, limitations) and the [decision records](adr/README.md). | **Reference** — [API](API.md) and [`openapi.yaml`](openapi.yaml), [Database](DATABASE.md), and the configuration table in the [main README](../README.md#configuration). |

## Diagrams

Mermaid sources live in [`diagrams/`](diagrams) next to rendered SVGs. GitHub renders the
` ```mermaid ` blocks embedded in these docs; the SVGs are for anywhere else.

| Diagram | Source | Rendered | Shown in |
| --- | --- | --- | --- |
| C4 system context | [`c4-context.mmd`](diagrams/c4-context.mmd) | [svg](diagrams/c4-context.svg) | [Architecture](ARCHITECTURE.md#system-context) |
| C4 containers | [`c4-container.mmd`](diagrams/c4-container.mmd) | [svg](diagrams/c4-container.svg) | [Architecture](ARCHITECTURE.md#containers) |
| C4 API components | [`c4-component.mmd`](diagrams/c4-component.mmd) | [svg](diagrams/c4-component.svg) | [Architecture](ARCHITECTURE.md#api-components) |
| Ticket state machine | [`ticket-state.mmd`](diagrams/ticket-state.mmd) | [svg](diagrams/ticket-state.svg) | [Architecture](ARCHITECTURE.md#ticket-lifecycle) |
| Sequence: authentication | [`sequence-auth.mmd`](diagrams/sequence-auth.mmd) | [svg](diagrams/sequence-auth.svg) | [Architecture](ARCHITECTURE.md#sign-in-and-authenticated-requests) |
| Sequence: waiting on the customer | [`sequence-pending.mmd`](diagrams/sequence-pending.mmd) | [svg](diagrams/sequence-pending.svg) | [Architecture](ARCHITECTURE.md#waiting-on-the-customer-pauses-the-clock) |
| Data flow, level 0 | [`dfd-level0.mmd`](diagrams/dfd-level0.mmd) | [svg](diagrams/dfd-level0.svg) | [Architecture](ARCHITECTURE.md#data-flow) |
| Data flow, level 1 | [`dfd-level1.mmd`](diagrams/dfd-level1.mmd) | [svg](diagrams/dfd-level1.svg) | [Architecture](ARCHITECTURE.md#data-flow) |
| Entity-relationship | [`erd.mmd`](diagrams/erd.mmd) | [svg](diagrams/erd.svg) | [Database](DATABASE.md#entity-relationship-diagram) |
| Deployment | [`deployment.mmd`](diagrams/deployment.mmd) | [svg](diagrams/deployment.svg) | [Architecture](ARCHITECTURE.md#deployment) |
