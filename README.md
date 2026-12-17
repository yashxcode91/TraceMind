# TraceMind

[![Architecture: Microservices](https://img.shields.io/badge/Architecture-Microservices-blue.svg)](#system-architecture)
[![Anomaly Detection: LSTM](https://img.shields.io/badge/Detection-LSTM%20Autoencoder-EE4C2C.svg)](#benchmark-results)
[![Local LLM: Ollama](https://img.shields.io/badge/LLM-Ollama%20Qwen%202.5-purple.svg)](#local-diagnosis-and-remediation)
[![Streaming: Kafka](https://img.shields.io/badge/Streaming-Apache%20Kafka-black.svg)](#streaming-pipeline)
[![Backend: Spring Boot](https://img.shields.io/badge/Backend-Spring%20Boot%203.3-green.svg)](#technology-stack)
[![Dashboard: React](https://img.shields.io/badge/Dashboard-React%2018%20%2B%20Vite-61DAFB.svg)](#dashboard)

**TraceMind** is a local-first AIOps demonstration project. It correlates structured logs across a small Spring Boot service stack, scores transaction sequences with an LSTM autoencoder, and uses a locally hosted language model to produce incident reports. A small set of allow-listed playbooks can change runtime configuration or restock demo inventory after a confidence check and a follow-up verification.

The payment, inventory, and notification services are simulations. The project is intended for local development and evaluation, not as a production payment or inventory system.

## Contents

- [Problem statement](#problem-statement--motivation)
- [Quick start](#quick-start)
- [System architecture](#system-architecture)
- [Dashboard](#dashboard)
- [Technology stack](#technology-stack)
- [Benchmark results](#benchmark-results)
- [Live demonstration](#live-demonstration-walkthrough)
- [Limitations and runtime state](#limitations-and-runtime-state)
- [Running tests](#running-tests)
- [Repository structure](#repository-structure)
- [Engineering design decisions](#engineering-design-decisions)
- [Maintainer](#maintainer)

---

## Problem Statement & Motivation

In distributed microservice architectures, transactions traverse isolated network boundaries, generating high-volume, disparate log streams. When system anomalies occur:
1. **Disconnected Telemetry:** Log lines lack shared transaction context, forcing engineers to manually correlate disparate timestamps across multiple services.
2. **Invisible Logic-Level Failures:** Critical failures often occur without runtime exceptions or stack traces (e.g., silent order declines, skipped downstream reservations, latent processing degradation). Traditional grep/regex rules keyed on `ERROR` alerts fail to identify these silent degradations.
3. **Alert Fatigue & Operational Delay:** Keyword matching yields high false-positive rates on normal transient warnings while missing actual sequence order inversions.

**TraceMind** bridges this gap by offering an autonomous loop: **Distributed Correlation → Unsupervised Detection → GenAI Diagnosis → Closed-Loop Auto-Remediation**.

---

## Quick Start

### Prerequisites

- Docker Engine 24+ with Docker Compose v2.
- At least 10 GB RAM allocated to Docker for Kafka, the JVM services, and local model inference.
- At least 5 GB free disk space. The first startup downloads the `qwen2.5:3b` model.

#### Configuring Docker Memory (Windows WSL2)
Create or update `%USERPROFILE%\.wslconfig`:
```ini
[wsl2]
memory=10GB
swap=4GB
```
Apply via PowerShell: `wsl --shutdown` and restart Docker Desktop. *(On macOS, adjust via Settings → Resources → Memory).*

---

### 1. Clone and configure

```bash
git clone https://github.com/yashxcode91/TraceMind.git
cd TraceMind
cp .env.example .env
```

Generate two values and paste them into `.env`, replacing the example values:

```bash
openssl rand -hex 32
openssl rand -hex 24
```

Set the following values in `.env`:

```dotenv
JWT_SECRET=<paste-first-output>
SERVICE_API_KEY=<paste-second-output>
ADMIN_USERNAME=admin
ADMIN_PASSWORD=<choose-a-unique-password-of-at-least-8-characters>
JWT_TTL_MINUTES=60
SESSION_COOKIE_SECURE=false
```

`SESSION_COOKIE_SECURE=false` is for the local HTTP setup. Set it to `true` only when the dashboard is served over HTTPS. The example values are rejected at startup until you replace them.

### 2. Start the stack

#### Standard CPU Mode (Default)
```bash
docker compose up -d --build
```

#### NVIDIA GPU mode

If the host has an NVIDIA GPU and NVIDIA Container Toolkit, use the override:

```bash
docker compose -f docker-compose.yml -f docker-compose.gpu.yml up -d --build
```

The CPU and GPU timings in the benchmark report are measurements from one machine, not a performance guarantee. On the first startup, `ollama-init` downloads `qwen2.5:3b` into the persistent Ollama volume. Check progress with `docker compose logs -f ollama-init`.

### 3. Open the dashboard

Open `http://localhost:3000` and sign in with the administrator credentials from `.env`. The dashboard landing page does not require login; operational pages do.

Check service status with:

```bash
docker compose ps
```

### Local endpoints and access

Every published port in the Compose file is bound to `127.0.0.1`. The payment and notification services have no host-published ports; they are reachable only on the Compose network.

| Service | Local URL | Access |
|---|---|---|
| Dashboard | `http://localhost:3000` | Login required for operations pages |
| Order gateway | `POST http://localhost:8081/orders` | No application login; request validation applies |
| Order lookup | `GET http://localhost:8081/orders/{id}` | `X-Service-Key` required |
| Anomaly detector | `http://localhost:8000/anomalies` | Session cookie or `X-Service-Key` |
| RCA agent | `http://localhost:8100/incidents` | Session cookie or `X-Service-Key` |
| Order admin | `http://localhost:8081/admin/config` | `X-Service-Key` required |
| Inventory admin | `http://localhost:8083/admin/inventory` | `X-Service-Key` required |
| Kafka (host tools) | `localhost:9092` | Local development only |
| Ollama (host tools) | `http://localhost:11434` | Local development only |

The order gateway accepts only `PROD-1`, `PROD-2`, and `PROD-3`; quantity must be 1–10,000 and amount must be from 0 to 1,000,000 with at most two decimal places. The zero amount is retained for the failure demonstration. Inventory and internal service requests also require the shared service key.

| Role | Permissions |
|---|---|
| `ADMIN` | View, acknowledge, trigger scenarios, manage users |
| `ENGINEER` | View and acknowledge |
| `VIEWER` | View only |

### Submit a sample order

```bash
curl -X POST http://localhost:8081/orders \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"local-demo","productId":"PROD-1","quantity":1,"amount":199.00}'
```

The response includes the generated trace ID. You can also run the normal, out-of-stock, and zero-amount scenarios from the dashboard's Manual Trigger panel.

### Stop the stack

```bash
docker compose down
```

The named volumes keep the Ollama model and RCA user database. `docker compose down -v` also deletes those volumes.

---

## System Architecture

```mermaid
flowchart TD
    subgraph SVC["Demo services · Spring Boot"]
        direction LR
        OS["order-service<br/>:8081"] -->|X-Trace-Id| PS["payment-service<br/>:8082"]
        OS -->|X-Trace-Id| IS["inventory-service<br/>:8083"]
        PS -->|X-Trace-Id| NS["notification-service<br/>:8084"]
    end

    SVC -->|"Structured JSON (stdout)"| FB["Filebeat (Docker Autodiscover)"]
    FB -->|Produce| KAF[("Apache Kafka · topic: logs")]

    subgraph AD["Anomaly detector · :8000"]
        direction LR
        DR["Drain3 Template Mining"] --> LS["LSTM Autoencoder (Reconstruction Error)"]
    end

    KAF -->|Consume| DR

    subgraph RCA["RCA agent · :8100"]
        direction LR
        LLM["Ollama Qwen 2.5 (3B)<br/>Incident report"] --> GATE{"Confidence >= 0.85<br/>and known playbook?"}
    end

    LS -->|"GET /anomalies · polled by agent"| LLM

    GATE -->|No| DIAG["DIAGNOSED_ONLY"]
    GATE -->|Yes| APPLY["Apply allow-listed playbook"]
    APPLY --> VER["Verify with a follow-up request"]
    VER -->|"Verified"| OK["AUTO_RESOLVED"]
    VER -->|"Not verified"| RB["Undo when safe"] --> ESC["ESCALATED_TO_HUMAN"]
    RB -->|"No safe undo"| ESC

    APPLY -.->|"config or restock"| SVC
    LS --> DASH["Operations Dashboard (:3000)"]
    GATE --> DASH
```

### Architectural Highlights

1. **Request correlation:** The order gateway generates a UUID for each request and propagates it through the Spring services in the `X-Trace-Id` header and SLF4J MDC. Client-provided trace IDs are ignored at the gateway.
2. **Log streaming:** Services write structured JSON to `stdout`. Filebeat discovers labeled containers and sends log events to Kafka, keyed by trace ID.
3. **Anomaly scoring:** Drain3 mines log templates. The LSTM autoencoder scores each assembled transaction sequence against its learned baseline; the score uses event structure, service identity, timing, and log level.
4. **Local diagnosis:** The RCA agent polls the detector and asks the local `qwen2.5:3b` model for a structured incident report using the log sequence and static service topology.
5. **Guarded remediation:** An action requires confidence of at least `0.85` and a match to a registered playbook. The agent verifies the result with a follow-up request. It reverses the configuration playbook when verification fails; inventory restocks have no safe automatic undo and are escalated instead.

### Streaming Pipeline

The anomaly detector consumes Kafka topic `logs`, groups events by the gateway-generated trace ID, waits for the trace to go idle, and then scores it. The detector exposes recent anomalies through `/anomalies`; the RCA agent reads that feed using the shared service key.

### Local Diagnosis and Remediation

Ollama runs locally in the Compose stack. The model returns a report; it does not choose arbitrary shell commands or endpoints. Only the registered `reject_invalid_amount` and `restock_inventory` playbooks can act. Incident reports and remediation evidence are kept in the RCA agent's bounded in-memory incident list.

---

## Dashboard

The React 18 and Vite dashboard is served by Nginx. Its landing page is unauthenticated; operational pages use backend-issued JWT session cookies and role checks.

### Landing page
![Landing Overview](docs/screenshots/landing.png)
*Project overview and pipeline walkthrough.*

### Sign-in
![Authentication Console](docs/screenshots/login.png)
*Login using the administrator credentials configured in `.env`.*

### Operations console
![Operations Console](docs/screenshots/dashboard.png)
*Service topology, anomaly timeline, incident reports, trigger controls, and remediation history.*

---

## Technology Stack

| Layer | Component | Technical Specification |
|---|---|---|
| **Microservices** | Java 17 / Spring Boot | Spring Boot 3.3.2, SLF4J MDC, Logstash Logback Encoder |
| **Request correlation** | Hand-rolled trace context | Servlet filters + `RestTemplate` interceptors using `X-Trace-Id`; not OpenTelemetry spans |
| **Log streaming** | Filebeat & Apache Kafka | Filebeat 8.13.4 Docker autodiscovery, Kafka 7.6.1, Zookeeper |
| **Template Parsing** | Drain3 Engine | Online template extraction, fixed-depth parse trees |
| **Anomaly Detection** | PyTorch Deep Learning | Bidirectional/Stacked LSTM Autoencoder (16.2K params, CPU-optimized) |
| **Root cause analysis** | Local generative AI | Ollama with `qwen2.5:3b`, JSON-mode output, required-field validation |
| **Remediation agent** | Python / FastAPI | FastAPI 0.111, SQLite user store, fixed HTTP playbooks; incidents are held in memory |
| **Frontend UI** | React 18 / Vite | Single-page application, custom CSS design system, Nginx reverse proxy |
| **Container runtime** | Docker Compose | 13 service definitions, including two one-shot initialization jobs |

---

## Benchmark Results

Results are from a 50,000-block LogHub HDFS_v1 sample and one 400-transaction fault-injection run. Full methodology, confusion matrices, limitations, and plots are in [`benchmark/RESULTS.md`](benchmark/RESULTS.md). These figures describe those evaluations, not expected production performance.

### LogHub HDFS_v1

The held-out set contains 9,708 normal and 1,464 anomalous sequences. ROC-AUC is **0.7930** and average precision is **0.5974**.

| Metric | LSTM (validation p99 threshold) | Keyword baseline (`ERROR`/`WARN`/`Exception`) |
|---|---|---|---|
| Precision | **0.839** | 0.304 |
| Recall | 0.374 | **0.656** |
| F1 | **0.517** | 0.416 |
| False-positive rate | **1.1%** (105) | 22.7% (2,200) |

At this operating point, the model produced about **21 times fewer false positives** than the keyword baseline, with lower recall. This is a result on the sampled HDFS dataset; it should not be generalized to other log sources without evaluation.

### Microservice fault injection

One run covered 400 transactions: 300 normal and 25 in each of four injected fault categories.

| Per-fault recall | Default v1 | Experimental v2 | Keyword baseline |
|---|---|---|---|
| `amount_zero` | 1.000 | 1.000 | 1.000 |
| `notification_down` | 1.000 | 1.000 | 1.000 |
| `out_of_stock` | 1.000 | 1.000 | 1.000 |
| `inventory_latency` | 0.200 | **1.000** | 0.000 |
| Overall F1 | 0.8421 | **0.9479** | 0.8571 |
| Overall false-positive rate | 3.3% | 3.7% | 0.0% |

The v2 model is experimental and is **not** the shipped default. The benchmark report documents cold-start false positives and the limits of this single-run comparison.

---

## Live Demonstration Walkthrough

Log in to the console (`http://localhost:3000/login`) using the credentials defined in your `.env`. Navigate to the **Manual Trigger Panel** to execute realistic failure scenarios:

1. **Baseline Transaction (`Normal Order`):**
   * Sends a transaction for `PROD-1` with quantity 1 and amount 199.00.
   * The gateway creates a trace ID and passes it across the downstream services.
2. **Logic Fault (`Out-of-Stock Order`):**
   * Attempts to reserve 5 units of `PROD-3`, which starts with 2 units.
   * Demonstrates a partial failure: the mock payment succeeds, then inventory rejects the reservation. If the detector and RCA agent classify the trace, the `restock_inventory` playbook can add demo stock.
3. **Gateway Validation Remediation (`Payment Zero Failure`):**
   * Sends an order with amount `0.0`, which the mock payment service declines.
   * If diagnosed with sufficient confidence, the `reject_invalid_amount` playbook enables the gateway's `rejectZeroAmount` runtime flag and verifies it with another zero-amount request.
   * A successful verification records `AUTO_RESOLVED`; a failed verification attempts to restore the flag and escalates the incident.

The detector and LLM are probabilistic components. The dashboard's incident outcome and score can vary with model state, timing, and the logs observed.

To reset the order runtime flag and seeded stock before repeating the fault scenarios, run `docker compose restart order-service inventory-service`.

---

## Limitations and Runtime State

- Payment processing is simulated; no money is charged. Notifications are mock log messages, not email, SMS, or push delivery.
- Order records and inventory stock are in memory and reset when their services restart. Restarting `inventory-service` restores the seeded stock.
- The RCA agent stores users in SQLite, but its bounded incident and remediation history is in memory and is lost when the agent restarts.
- `restock_inventory` changes demo stock. If verification fails, there is no safe automatic inverse; the added stock remains and the incident is escalated.
- The default detector is model v1. Model v2 is experimental and has shown cold-start false positives; see the benchmark report before trying it.
- Docker Compose publishes host ports on loopback and uses local HTTP. A remote deployment needs a separately configured TLS reverse proxy, secure cookies, and network policy; those deployment steps are not provided here.

---

## Running Tests

The project test target runs Python unit tests for the detector and RCA agent, static Compose configuration checks, Maven tests for all four Java services, and Node tests for dashboard utilities. It does not start Docker, Kafka, or Ollama.

You need Python 3.11+, Java 17+, Maven, Node.js, and npm. Create a virtual environment, install the Python test dependencies, then run:

```bash
python3 -m venv .venv
.venv/bin/python -m pip install -r tests/requirements-test.txt
make test PYTHON_BIN=.venv/bin/python
```

You can run individual suites with `python -m unittest discover -s tests -v` from `anomaly-detector/` or `rca-agent/`, `mvn test` from a Java service directory, and `npm test` from `dashboard/`.

---

## Repository Structure

```
TraceMind/
├── services/                     # Microservice Implementations (Java 17, Spring Boot 3.3)
│   ├── order-service/            # Gateway entry point, validation filter & runtime actuation
│   ├── payment-service/          # Simulated payment and best-effort notification call
│   ├── inventory-service/        # Stock management & reservation logic
│   └── notification-service/     # Notification mock that writes to the service log
├── log-pipeline/                 # Log Harvesting & Stream Ingestion (Filebeat -> Kafka)
├── anomaly-detector/             # Unsupervised Anomaly Engine (FastAPI, Drain3, PyTorch)
│   ├── app/                      # Feature extractor, LSTM model definition, scoring engine
│   ├── training/                 # Offline training pipeline for baseline sequence learning
│   └── models/                   # Pretrained models, Drain3 state, and threshold metadata
├── rca-agent/                    # GenAI Diagnostic & Remediation Engine (FastAPI, Ollama)
│   └── app/                      # Dependency topology, LLM client, self-healing playbooks
├── dashboard/                    # React 18 Operations Console (Vite, Nginx reverse proxy)
│   ├── src/components/           # Topology graph, timeline, remediation audit panels
│   └── src/pages/                # Landing page, auth routes, operational dashboard
├── benchmark/                    # Reproducibility Suite (HDFS evaluation & fault injection)
│   ├── results/                  # Serialized metrics, ROC curves, timing evaluations
│   └── RESULTS.md                # Full benchmarking methodology and evaluation logs
├── docker-compose.yml            # Primary multi-container definition (13 services)
├── docker-compose.gpu.yml        # NVIDIA container toolkit GPU override configuration
├── Makefile                      # `make test` entry point
├── scripts/test-all.sh           # Runs all local test suites
├── tests/                         # Compose configuration tests and Python test dependencies
└── .env.example                  # Environment configuration template
```

---

## Engineering Design Decisions

- **Trace correlation:** The project uses generated UUIDs, SLF4J MDC, servlet filters, and HTTP interceptors to correlate requests without adding an OpenTelemetry SDK.
- **Unsupervised scoring:** The default model is trained on healthy sequences. Structural differences can increase reconstruction error, but the detector still requires calibration and operational review.
- **Bounded playbooks:** The agent checks confidence, requires a matching registered playbook, and verifies actions with a follow-up request. Rollback depends on the action: configuration can be reverted, while an inventory addition is escalated if verification fails.

---

## Maintainer

Developed and maintained by **Yash Rai**.  
For inquiries, contributions, or discussions, please visit [https://github.com/yashxcode91/TraceMind](https://github.com/yashxcode91/TraceMind).
