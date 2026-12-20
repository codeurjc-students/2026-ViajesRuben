# TripMate: A web application for collaborative group trip planning with AI assistance

[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=codeurjc-students_2026-ViajesRuben&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=codeurjc-students_2026-ViajesRuben)

## Description

**TripMate** is a web application that lets a group of people plan a trip together: create the trip, build its day-by-day itinerary through activities, invite other participants, and collaborate on the plan. It includes an AI assistant able to generate itinerary proposals based on the destination, dates, budget, and preferences of the group, which the user can review and accept before adding them to the trip. Each trip can also have its own Telegram group, linked to the trip by a TripMate bot, so participants can talk about the trip in a messaging app they already use, receive their invitations there, and be notified when the plan changes. The project is initially developed as a monolithic application, designed to evolve in a second thesis project (TFG2) into a distributed services architecture.

## Version 1.0

Version 1.0 adds the advanced functionality (A1–A6) to version 0.2: an AI assistant that works on the itinerary, and a Telegram group for each trip.

- **AI proposals:** the creator and the participants describe what the group likes, and the AI proposes activities for the destination, dates and budget of the trip. Each proposal is accepted or rejected one by one.
- **AI reorganization:** the creator asks the AI to move activities taking the detected conflicts into account, reviews the dates and times before and after, and accepts or rejects the changes.
- **Telegram account:** each user connects their Telegram account to TripMate from their profile, through the TripMate bot.
- **Trip group:** the creator creates the trip's Telegram group with one button, and the bot links it to the trip.
- **Invitations by Telegram:** the participants with a connected account get the invite link of the group in a private message.
- **Notifications:** the group is told when the dates, the itinerary or the participants of the trip change.

The database schema is now managed with Flyway migrations, so the data of version 0.2 is kept on [upgrading](docs/execution.md#upgrading-from-a-previous-version), the dependencies were updated to their latest versions, and the issues reported by the static code analysis were fixed. See [Features of version 1.0](docs/functionalities.md#features-of-version-10) for each feature with its screenshots.

<p>
  <img src="docs/images/screenshots/v1.0/ai-generator.png" alt="AI activity proposals" width="400"/>
  <img src="docs/images/screenshots/v1.0/ai-reorganization.png" alt="AI reorganization of the itinerary" width="400"/>
</p>
<p>
  <img src="docs/images/screenshots/v1.0/profile-telegram.png" alt="Telegram account on the profile" width="400"/>
  <img src="docs/images/screenshots/v1.0/trip-telegram.png" alt="Telegram group of a trip" width="400"/>
</p>

> **Project status:** version 1.0 contains the basic (B1–B8), intermediate (I1–I10) and advanced (A1–A6) functionality of TFG 1. The AI assistant and the Telegram integration are optional: without their keys the application runs with a fake AI provider and without Telegram.

### Video

Video of version 1.0: [Advanced functionality video](https://youtu.be/Wl-lZronh3I)

### Version 0.2

Version 0.2 adds the intermediate functionality (I1–I10) to the basic one of version 0.1, and turns TripMate into a tool to plan a trip as a group:

- **Public itineraries:** any user can publish their trips. The home page shows the latest public itineraries, a public page lists all of them with a search by name or destination, and anyone can open one in a read-only preview, day by day.
- **Copying:** a registered user copies a public itinerary into their own trips, optionally from a new start date, and then edits it freely.
- **Invitations by email:** the creator of a trip invites people by email. The invited person accepts or rejects from the link of the email or from "Mis viajes".
- **Participants:** the creator sees who joined and can remove them, and a participant can leave the trip.
- **Collaborative itinerary:** the creator and the participants create, edit and delete any activity. Every change is recorded in a change log (who, what and when) shown on the trip page.
- **Spending charts:** spending by category against the budget, and cumulative spending over the days of the trip.
- **Administrator:** a dashboard with the totals of users, trips and activities, and the moderation of public itineraries (unpublishing one keeps the user's trip).

See [Features of version 0.2](docs/functionalities.md#features-of-version-02) for each one with its screenshots.

<p>
  <img src="docs/images/screenshots/v0.2/public-itineraries.png" alt="Public itineraries page with search" width="400"/>
  <img src="docs/images/screenshots/v0.2/invitations.png" alt="Invitations of a trip" width="400"/>
</p>
<p>
  <img src="docs/images/screenshots/v0.2/change-log.png" alt="Collaborative itinerary and change log" width="400"/>
  <img src="docs/images/screenshots/v0.2/spending-charts.png" alt="Spending charts" width="400"/>
</p>

Video of version 0.2: [Intermediate functionality video](https://youtu.be/-2BguX7AQck)

### Version 0.1

Version 0.1 was the first working version of TripMate. A visitor could browse example itineraries on the public home page (public itineraries since 0.2), register and log in. A registered user can edit their profile, create their own trips with a cover image, and build the day-by-day itinerary of each trip with activities (with image, time, location, category and cost). They can follow the remaining budget and see warnings when activities overlap, fall outside the dates of the trip or exceed the budget. The administrator can search, edit, block and unblock users, and search, review and delete any trip. The application runs as a single Docker image with MySQL, published on DockerHub. These are the features B1–B8; see [Features of version 0.1](docs/functionalities.md#features-of-version-01).

<p>
  <img src="docs/images/screenshots/home-public.png" alt="Public home page of version 0.1" width="400"/>
  <img src="docs/images/screenshots/trip-itinerary.png" alt="Trip itinerary day by day" width="400"/>
</p>

Video of version 0.1: [Basic functionality video](https://youtu.be/47QNyhBgbxg)

### Next versions

- **TFG 2:** the deployment of the application on a server, and its evolution towards a distributed services architecture.

## Running the application

The only requirement is [Docker](https://docs.docker.com/get-docker/) with Docker Compose 2.34.0 or later, and port 443 free. Nothing needs to be cloned: the Compose file is published on DockerHub as an OCI artifact, and it starts the application (image `rubenruiz7/tripmate`) and MySQL:

```bash
docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest up -d --yes
```

Compose lists the variables of the file and asks for confirmation before running an application downloaded from a registry; `--yes` answers yes to that question. Remove it to review the variables first. The tag selects the version: `latest` is the last release, `1.0` (or any other release, written `MAJOR.MINOR`) a fixed one, and `dev` the last version of `main`.

Open https://localhost/ (the browser warns about the self-signed certificate) and log in as `admin@tripmate.com` with the password `admin`, or as one of the sample users, all with the password `Demo-2026`: `ana@tripmate.com`, `carlos@tripmate.com` or `laura@tripmate.com`. `SAMPLE_DATA=false` starts the application without the sample users and trips. The complete instructions (Windows, Mac and Linux, versions, sample data, stopping, and deployment on an external server) are in [Execution](docs/execution.md). To run it from the source code, see [Running and editing the code](docs/development-guide.md#running-and-editing-the-code).

## Documentation

- [Objectives](docs/objectives.md)
- [Methodology](docs/methodology.md)
- [Features](docs/functionalities.md)
  - [Features of version 1.0](docs/functionalities.md#features-of-version-10)
  - [Features of version 0.2](docs/functionalities.md#features-of-version-02)
  - [Features of version 0.1](docs/functionalities.md#features-of-version-01)
  - [Detailed features](docs/functionalities.md#detailed-features)
- [Analysis](docs/analysis.md)
- [Execution](docs/execution.md)
  - [Requirements](docs/execution.md#requirements)
  - [Running the application](docs/execution.md#running-the-application)
  - [Accessing the application](docs/execution.md#accessing-the-application)
  - [Sample data](docs/execution.md#sample-data)
  - [Running with and without sample data](docs/execution.md#running-with-and-without-sample-data)
  - [Emails](docs/execution.md#emails)
  - [AI](docs/execution.md#ai)
  - [Telegram](docs/execution.md#telegram)
  - [Upgrading from a previous version](docs/execution.md#upgrading-from-a-previous-version)
  - [Deploying on an external server](docs/execution.md#deploying-on-an-external-server)
- [Development guide](docs/development-guide.md)
  - [Introduction](docs/development-guide.md#introduction)
  - [Technologies](docs/development-guide.md#technologies)
  - [Tools](docs/development-guide.md#tools)
  - [Architecture](docs/development-guide.md#architecture)
    - [Deployment](docs/development-guide.md#deployment)
    - [Security](docs/development-guide.md#security)
    - [REST API](docs/development-guide.md#rest-api)
  - [Quality control](docs/development-guide.md#quality-control)
    - [Types of tests](docs/development-guide.md#types-of-tests)
    - [Traceability between tests and features](docs/development-guide.md#traceability-between-tests-and-features)
    - [Test statistics](docs/development-guide.md#test-statistics)
    - [Static code analysis](docs/development-guide.md#static-code-analysis)
    - [Code size](docs/development-guide.md#code-size)
  - [Development process](docs/development-guide.md#development-process)
    - [Versioning](docs/development-guide.md#versioning)
  - [Running and editing the code](docs/development-guide.md#running-and-editing-the-code)
  - [Design decisions](docs/development-guide.md#design-decisions)
- [REST API documentation](https://raw.githack.com/codeurjc-students/2026-ViajesRuben/main/docs/api/api-docs.html)
- [Tracking](docs/tracking.md)
- [Authors](docs/authors.md)
- [AI tools usage (detailed)](docs/AI_USAGE.md)
- [Changelog](CHANGELOG.md)

## AI Tools Usage

- **Phase 1 (definition of features and screens):** Claude (Anthropic, Claude Opus 5.5, chat) was used to compare instant messaging platforms (WhatsApp and Telegram) for the optional instant messaging part, to design the Telegram integration and to review this README against the TFG guidelines.
- **Phase 2 (repository, tests and CI):** Claude (Anthropic, Claude Opus 5.5, chat) was used as a guide to set up the project structure, the automated tests, the CI workflows, static code analysis; and to restructure the documentation. All generated content was reviewed, understood and adapted before being added to the repository.
- **Phase 3 (basic functionality, B1–B8):** Claude Code (Anthropic, Opus 5.5 for planning and Sonnet 5.5 for implementation) was used as a support agent to plan, write some parts of the code and tests, and help document each feature; the student approved each plan, reviewed and changed the generated code, and verified every stage before committing.
- **Phase 4 (intermediate functionality, I1–I10):** Claude Code (Anthropic, Opus 5.5 for planning and Sonnet 5.5 for implementation) was used in the same way for every feature (I1–I10); the student decided the scope (for example, that participants edit any activity of the itinerary), approved each plan, reviewed the generated code and verified every stage before committing.
- **Phase 5 (advanced functionality, A1–A6):** Claude Code (Anthropic, Opus 5.5 for planning and Sonnet 5.5 for implementation) was used in the same way for every feature (A1–A6) and the documentation; the student set the scope, approved each plan, reviewed and edited some parts of the generated code and verified every stage before committing.

Detailed information about each use of AI tools is available in [AI_USAGE.md](docs/AI_USAGE.md).
