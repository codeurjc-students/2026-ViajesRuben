[← Back to README](../README.md)

# Features

## Index

- [Features of version 1.0](#features-of-version-10)
- [Features of version 0.2](#features-of-version-02)
- [Features of version 0.1](#features-of-version-01)
- [Detailed features](#detailed-features)
  - [Basic functionality (version 0.1)](#basic-functionality-version-01)
  - [Intermediate functionality (version 0.2)](#intermediate-functionality-version-02)
  - [Advanced functionality (version 1.0)](#advanced-functionality-version-10)

## Features of version 1.0

Version 1.0 adds the advanced functionality (A1–A6) to version 0.2. An AI assistant proposes activities and reorganizes the itinerary, always with manual review, and each trip can have its own Telegram group, where its participants are invited and told about the changes. Both integrations are optional. The database schema is now managed with Flyway, so the data of version 0.2 is kept on [upgrading](execution.md#upgrading-from-a-previous-version). The screenshots below are the ones shown in the [video](../README.md#video).

### AI proposals (A1)

The creator and the participants open the generator from the itinerary with "Proponer con IA", write what the group likes and get proposals for the destination, dates and budget of the trip. Each proposal is a card with its day, schedule, category, place, cost and description, with "Aceptar" and "Rechazar": only accepted ones are added to the itinerary, and they appear in the change log like any activity. Proposals are not stored. The administrator's dashboard counts the requests made to the AI.

![AI activity proposals](images/screenshots/v1.0/ai-generator.png)
![Administrator dashboard with the AI requests](images/screenshots/v1.0/admin-dashboard.png)

### AI reorganization (A2)

The creator of a trip with activities opens "Reorganizar con IA" in the itinerary. The page shows the detected conflicts and, after "Proponer reorganización", each change with the date and times before and after. The changes are accepted or rejected all together. Only dates and times change: nothing is added, removed or renamed, and a cost above the budget is not fixed.

![AI reorganization before and after](images/screenshots/v1.0/ai-reorganization.png)

### Telegram account (A3)

A regular user connects their Telegram account from the "Telegram" card of their profile: "Conectar Telegram" opens a one-time link to the TripMate bot, valid for 15 minutes, and pressing "Iniciar" there connects the account. "Desconectar" removes the connection. The administrator has no Telegram connection.

![Telegram card of the profile](images/screenshots/v1.0/profile-telegram.png)
![Reply of the bot](images/screenshots/v1.0/telegram-bot-reply.png)

### Telegram group of a trip (A4)

The creator, with their Telegram account connected, presses "Crear grupo de Telegram" on the trip page. Telegram opens to add the bot to a group as administrator, and the bot links the group to the trip and welcomes it.

![Telegram block of a trip](images/screenshots/v1.0/trip-telegram.png)
![Welcome of the bot in the group](images/screenshots/v1.0/telegram-group-welcome.png)

### Invitations by Telegram (A5)

The participants with a connected account get a private message from the bot with the invite link of the group and a link to the trip: when the group is linked, or when they accept an invitation to a trip that already has one. The bot does not check who joins with the link or remove members from the group.

![Invitation to the group in a private message](images/screenshots/v1.0/telegram-invitation.png)

### Notifications in the group (A6)

The group gets one message for each change of the start or end date of the trip, each activity added, edited or deleted, and each person who joins, leaves or is removed. Each message has a link to the trip.

![Change notification in the group](images/screenshots/v1.0/telegram-notification.png)

## Features of version 0.2

Version 0.2 adds the intermediate functionality (I1–I10) to version 0.1. Trips can be published and copied, and they are planned as a group: the creator invites people by email, and the participants build the itinerary together, with a change log and spending charts. The administrator has a dashboard and moderates the public itineraries. The screenshots below are the ones shown in the [video of version 0.2](https://youtu.be/-2BguX7AQck).

### Public itineraries (I7, I8)

The home page shows the latest public itineraries (the trips their creators published) three at a time, each with its author, and a "Ver todos" link. "Viajes públicos", in the header, lists every public itinerary, newest first, ten at a time, with a search by trip name or destination. Anyone opens one in a read-only preview, day by day, without logging in.

![Home page with the public itineraries](images/screenshots/v0.2/home-public-itineraries.png)
![Public itineraries page](images/screenshots/v0.2/public-itineraries.png)

### Publishing and copying an itinerary (I7, I9)

The creator publishes or unpublishes a trip with one button on the trip page, and a "Público" badge marks it there and in "Mis viajes". In a public itinerary, "Copiar en tu cuenta" creates a new trip of the user with its activities and images, optionally from a new start date; a visitor is asked to log in first.

![Published trip](images/screenshots/v0.2/trip-published.png)
![Copying a public itinerary](images/screenshots/v0.2/copy-trip.png)

### Invitations (I1, I2)

The creator invites people from the "Invitaciones" section of the trip page, with an email address. The invited person receives an email with a link to the invitation page, and also sees the invitation in "Mis viajes" under "Invitaciones pendientes", where they accept or reject it. The creator's list shows whether each invitation is pending, accepted or rejected.

![Invitations of a trip](images/screenshots/v0.2/invitations.png)
![Pending invitations in My trips](images/screenshots/v0.2/pending-invitations.png)

### Participants (I3)

Accepting makes the user a participant: the trip appears in their "Mis viajes", whose cards show how many people joined each trip. The "Participantes" section of the trip page lists who joined; the creator can remove anyone, and a participant can leave the trip.

![Participants of a trip](images/screenshots/v0.2/participants.png)

### Collaborative itinerary and change log (I4)

The creator and the participants create, edit and delete any activity of the trip, and each activity says who added it. Every change is recorded in the "Historial de cambios" section (who, what and when, with the changed fields of an edit), which shows the latest changes first.

![Collaborative itinerary and change log](images/screenshots/v0.2/change-log.png)

### Spending charts (I5)

The "Gastos" section of the trip page shows the spending by category with the total against the budget, and the cumulative spending over every day of the trip with the budget as a reference line. It is updated when the activities change.

![Spending charts](images/screenshots/v0.2/spending-charts.png)

### Administrator: dashboard and moderation of public itineraries (I6, I10)

"Panel" shows the totals of users, trips and activities of the platform, with links to the user management and trip moderation pages. On the public itineraries page and in the preview, the administrator has a "Despublicar" button: the itinerary leaves the public pages and the user keeps the trip, unpublished.

![Administrator dashboard](images/screenshots/v0.2/admin-dashboard.png)
![Administrator unpublishing a public itinerary](images/screenshots/v0.2/admin-unpublish.png)

## Features of version 0.1

Version 0.1 is the basic functionality (B1–B8). A visitor can look at the example itineraries (public itineraries since 0.2), register and log in. A registered user manages their profile, their trips and the day-by-day itinerary of each trip, and is warned about conflicts. The administrator manages users and trips. The screenshots below are the ones shown in the [video of version 0.1](https://youtu.be/47QNyhBgbxg).

### Public home page and example itineraries (B1)

Anyone can open the home page without logging in. It has a short introduction with the buttons to register or log in, the example itineraries three at a time (since version 0.2, the public itineraries), and a box that explains in three steps how TripMate works. An example card shows the cover, the destination, the number of days, the budget and the first activity of each of its first three days. "Ver itinerario completo" opens a read-only preview of the whole itinerary, day by day.

![Public home page](images/screenshots/home-public.png)
![Example itinerary preview](images/screenshots/example-trip.png)

### Registration, login and profile (B2, B3)

A visitor registers with a name, an email and a password (with validation in the form and in the server) and is logged in at once. A registered user can log out, edit their name and email, change the password (the current one is required) and upload, replace or delete their avatar. The header always shows the avatar and the name.

![Registration page](images/screenshots/register.png)
![Profile page](images/screenshots/profile.png)

### My trips (B4)

"Mis viajes" lists the trips of the logged-in user, ten at a time, with a "Más resultados" button. A trip has a name, destination, dates, an optional budget and description, and an optional cover image (a default image is shown without one). Only its creator can edit or delete it, and deleting asks for confirmation.

![My trips](images/screenshots/my-trips.png)
![Trip form](images/screenshots/trip-form.png)

### Itinerary (B5)

The trip page shows the itinerary one day at a time, with a tab for every day of the trip and the activities of the selected day in time order. An activity has a name, a day inside the trip, optional start and end times, a location, a description, a cost, a category and an optional image. The page also shows the budget and what remains of it. The selected day is part of the URL.

![Trip itinerary](images/screenshots/trip-itinerary.png)
![Activity form](images/screenshots/activity-form.png)

### Conflict detection (B6)

Above the itinerary, the creator (since version 0.2, everyone who opens the trip) sees a warning when activities of the same day overlap in time, when an activity is outside the dates of the trip, or when the total cost is above the budget. The warnings never prevent saving, and the activities outside the dates have an "Editar" link.

![Conflict warning](images/screenshots/conflicts.png)

### Administrator: users and trips (B7, B8)

The administrator has two more pages. "Usuarios" lists and searches users, edits their name and email, and blocks or unblocks them; a blocked user cannot log in and loses the open session. "Viajes" lists and searches the trips of every user; the administrator opens any trip in read-only mode and can delete it, but not edit it.

![Administrator: users](images/screenshots/admin-users.png)
![Administrator: trips](images/screenshots/admin-trips.png)

## Detailed features

Each feature has an identifier so that it can be traced to its automated tests (see the [traceability matrix](development-guide.md#traceability-between-tests-and-features)). The _Status_ column says whether it is implemented and in which version.

### Basic functionality (version 0.1)

| ID  | Feature                                                                                                                                                                                                                                                                                                                   | User type                                             | Status               |
| --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------- | -------------------- |
| B1  | Browse the public home page with its itineraries, three at a time, and open them in a read-only preview, day by day. In version 0.1 they were the example itineraries (the trips created by the administrator); in version 0.2 they became the public itineraries (I7–I10), the trips that any user publishes.            | Anonymous                                             | ✅ Implemented (0.1) |
| B2  | Register a new account and log in. The new user is always a regular user, and the administrator's email cannot be registered.                                                                                                                                                                                             | Anonymous                                             | ✅ Implemented (0.1) |
| B3  | Log out, and view and edit one's own profile (name, email, password, avatar). The administrator can only change their avatar, because their data comes from the configuration.                                                                                                                                            | Registered                                            | ✅ Implemented (0.1) |
| B4  | Create, view, edit, and delete one's own trips, including a cover image.                                                                                                                                                                                                                                                  | Registered (trip creator)                             | ✅ Implemented (0.1) |
| B5  | Create, view, edit, and delete activities in a trip's itinerary, including an image, and browse the itinerary day by day. The trip page also shows the remaining budget. Since version 0.2 the participants of the trip can also do it (I4).                                                                              | Registered (trip creator; trip participant since 0.2) | ✅ Implemented (0.1) |
| B6  | Conflict detection: overlapping activities on the same day, activities outside the trip's date range, and total activity cost exceeding the trip budget. They are warnings that never block saving, shown to the trip creator and, since version 0.2, to everyone who can open the trip (participants and administrator). | Registered (trip creator, trip participant)           | ✅ Implemented (0.1) |
| B7  | User management: list and search users, edit their name and email, and block or unblock accounts. The administrator's own account cannot be edited or blocked here.                                                                                                                                                       | Administrator                                         | ✅ Implemented (0.1) |
| B8  | Trip moderation: list and search all trips, view any trip in read-only mode (with its itinerary), and delete inappropriate trips. The administrator does not edit other users' trips.                                                                                                                                     | Administrator                                         | ✅ Implemented (0.1) |

### Intermediate functionality (version 0.2)

| ID  | Feature                                                                                                                                                                                                                                                                                | User type                      | Status               |
| --- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------ | -------------------- |
| I1  | Invite users to a trip by email, also an email without an account yet; the invited person receives an email with a link to respond. Only the creator invites and sees the trip's invitations.                                                                                          | Trip creator                   | ✅ Implemented (0.2) |
| I2  | Accept or reject an invitation, from the email link or from the pending invitations section in "My Trips". Accepting makes the user a participant, who can then open the trip and sees it in "My Trips".                                                                               | Registered (invited user)      | ✅ Implemented (0.2) |
| I3  | Manage participants: the creator, the participants and the administrator see who joined the trip (only the creator sees their emails); the creator removes participants, and a participant can leave the trip.                                                                         | Trip creator, trip participant | ✅ Implemented (0.2) |
| I4  | Collaborative itinerary: the creator and the participants create activities and edit or delete any activity of the trip; every change is recorded in a change log (who, what and when) that the members read on the trip page. The administrator only reads the itinerary and its log. | Trip creator, trip participant | ✅ Implemented (0.2) |
| I5  | Spending charts on the trip page (spending by category against the budget, cumulative spending per day).                                                                                                                                                                               | Trip creator, trip participant | ✅ Implemented (0.2) |
| I6  | Platform metrics dashboard with the totals of users, trips, activities and, from version 1.0, AI requests.                                                                                                                                                                             | Administrator                  | ✅ Implemented (0.2) |
| I7  | Public itineraries: the creator publishes or unpublishes their own trips; published trips are shown in a carousel on the public home page and opened in a read-only preview, day by day.                                                                                               | Trip creator, Anonymous        | ✅ Implemented (0.2) |
| I8  | Public itineraries page: the complete list of published trips, with a search by name or destination, paginated.                                                                                                                                                                        | Anonymous                      | ✅ Implemented (0.2) |
| I9  | Copy a public itinerary to one's own account: the trip, its activities and its images are copied into a new trip of the user, who can then edit it freely.                                                                                                                             | Registered                     | ✅ Implemented (0.2) |
| I10 | Moderation of public itineraries: the administrator unpublishes a public itinerary, which removes it from the public list but keeps the user's trip; serious cases are still handled by deleting the trip (B8) or blocking its author (B7).                                            | Administrator                  | ✅ Implemented (0.2) |

### Advanced functionality (version 1.0)

| ID  | Feature                                                                                                                                                                                                                                                                                 | User type                      | Status               |
| --- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------ | -------------------- |
| A1  | Generation of itinerary proposals via AI, based on destination, dates, budget, and the group's preferences, opened from the trip's itinerary ("Proponer con IA"). Each proposal is reviewed and accepted or rejected; only accepted ones are added, as activities.                      | Trip creator, trip participant | ✅ Implemented (1.0) |
| A2  | Reorganization of an existing itinerary via AI, taking already-detected conflicts into account, with manual review and acceptance, opened from the trip's itinerary ("Reorganizar con IA"). It only changes the date and times of existing activities.                                  | Trip creator                   | ✅ Implemented (1.0) |
| A3  | Connect a Telegram account from the user profile (through a one-time link to the TripMate bot) and disconnect it. The administrator has no Telegram connection.                                                                                                                         | Registered                     | ✅ Implemented (1.0) |
| A4  | Create the trip's Telegram group with a single button: Telegram opens to choose a group (created beforehand) and add the TripMate bot as administrator, and the bot links the group to the trip.                                                                                        | Trip creator                   | ✅ Implemented (1.0) |
| A5  | Invitations through Telegram: participants with a connected account receive a private message from the bot with the group invite link and a link to the trip, when the group is linked or when they join a trip that has one. The bot does not approve join requests or remove members. | Trip participants              | ✅ Implemented (1.0) |
| A6  | Notifications in the trip's Telegram group when the start or end date, the itinerary, or the participants of the trip change.                                                                                                                                                           | Trip participants              | ✅ Implemented (1.0) |

The Telegram integration is optional for users: every feature of the trip works without a Telegram account.
