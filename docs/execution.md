[← Back to README](../README.md)

# Execution

This page explains how to run TripMate from the published Docker images, without cloning the repository. To run it from the source code and edit it, see [Running and editing the code](development-guide.md#running-and-editing-the-code).

## Index

- [Requirements](#requirements)
- [Running the application](#running-the-application)
  - [What works without keys](#what-works-without-keys)
- [Accessing the application](#accessing-the-application)
- [Sample data](#sample-data)
- [Running with and without sample data](#running-with-and-without-sample-data)
- [Emails](#emails)
  - [Seeing the emails: the test inbox](#seeing-the-emails-the-test-inbox)
  - [Email settings](#email-settings)
  - [Sending real emails with Gmail](#sending-real-emails-with-gmail)
  - [Links that work from another device](#links-that-work-from-another-device)
- [AI](#ai)
  - [AI settings](#ai-settings)
  - [Using Google Gemini](#using-google-gemini)
- [Telegram](#telegram)
  - [Telegram settings](#telegram-settings)
  - [Creating the bot](#creating-the-bot)
  - [Connecting your account](#connecting-your-account)
  - [Creating the group of a trip](#creating-the-group-of-a-trip)
  - [Receiving the group by Telegram](#receiving-the-group-by-telegram)
  - [Trip changes in the group](#trip-changes-in-the-group)
- [Stopping and resetting](#stopping-and-resetting)
- [Upgrading from a previous version](#upgrading-from-a-previous-version)
- [Deploying on an external server](#deploying-on-an-external-server)

## Requirements

The only requirement is Docker with Docker Compose **2.34.0 or later** (older versions cannot run a Compose file from a registry), and port **443** free on the machine.

| System        | What to install                                                                                                                                                                                                               |
| ------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Windows / Mac | [Docker Desktop](https://docs.docker.com/desktop/) (it includes Docker Compose). Start it before running the commands                                                                                                         |
| Linux         | [Docker Engine](https://docs.docker.com/engine/install/) and the [Docker Compose plugin](https://docs.docker.com/compose/install/linux/). On Linux, `docker` commands may need `sudo`, or add your user to the `docker` group |

Check the version with `docker compose version`.

## Running the application

The Compose file is published on DockerHub as an OCI artifact ([`rubenruiz7/tripmate-compose`](https://hub.docker.com/r/rubenruiz7/tripmate-compose)). It starts the application (image [`rubenruiz7/tripmate`](https://hub.docker.com/r/rubenruiz7/tripmate), which contains the web client and the server) and a MySQL database. Nothing else has to be downloaded.

**Last release (`latest`):**

```bash
docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest up -d --yes
```

**A specific version (`1.0`):**

```bash
docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:1.0 up -d --yes
```

Compose lists the variables of the file and asks for confirmation before running an application downloaded from a registry; `--yes` answers yes. Remove it to review the variables first. Every release is published with the tags `x.y.0`, `x.y` and `latest`, for example `1.0.0`, `1.0` and `latest`; earlier releases, such as `0.2`, can still be run. `dev` is the last version of the `main` branch.

The first start downloads the images and initializes MySQL, so it can take one or two minutes. To see when the application is ready:

```bash
docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest logs -f app
```

**The default configuration works as it is.** All the settings are environment variables with a default value, so no file has to be created or edited. The defaults are for development and demos only; see [Deploying on an external server](#deploying-on-an-external-server) for what to change outside your own machine.

### What works without keys

No key or account is needed: everything in the application can be used with the default configuration, except what depends on an external service.

| Feature                              | Without keys                                                                         | With keys                                  |
| ------------------------------------ | ------------------------------------------------------------------------------------ | ------------------------------------------ |
| AI proposals and reorganization      | They work with a fake provider that answers fixed results and sends nothing outside  | Google Gemini answers (see [AI](#ai))      |
| Telegram account, group and messages | Telegram is off: the application says that it is not available and never contacts it | Your own bot (see [Telegram](#telegram))   |
| Invitation emails                    | They are caught by the test inbox                                                    | A real SMTP server (see [Emails](#emails)) |

The keys of the AI and Telegram go **only in a `.env` file, which is never committed**.

## Accessing the application

Open **https://localhost/** in the browser. The certificate is self-signed, so the browser shows a warning: accept it to continue (in Chrome, _Advanced → Proceed to localhost_). The REST API is at https://localhost/api/v1/ and is documented [here](https://raw.githack.com/codeurjc-students/2026-ViajesRuben/main/docs/api/api-docs.html). The emails that the application sends (invitations) are caught by a test inbox at http://localhost:8025, see [Emails](#emails).

Log in with one of the accounts of the [sample data](#sample-data) (the administrator is `admin@tripmate.com` with the password `admin`). Without logging in you see the public home page and the public itineraries. Any person can also register their own account at `/register`.

## Sample data

While `SAMPLE_DATA` is `true` (the default), the application creates at start-up, if they do not exist, three regular users and their trips, and three trips of the administrator. All the sample users have the same password (`SAMPLE_USERS_PASSWORD`, `Demo-2026` by default):

| Account       | Email                 | Password    | Role          | Trips                                                                                                                                  | Public trips      |
| ------------- | --------------------- | ----------- | ------------- | -------------------------------------------------------------------------------------------------------------------------------------- | ----------------- |
| Administrator | `admin@tripmate.com`  | `admin`     | Administrator | 3, in Spanish, with a cover photo and activities on every day: "Roma en cinco días", "Escapada a las Maldivas" and "Lo mejor de Tokio" | All three         |
| Ana García    | `ana@tripmate.com`    | `Demo-2026` | Regular user  | 12 (so "Mis viajes" has a second page of "Más resultados"). "Lisbon getaway" has 7 activities and "Summer in Rome" 4                   | "Lisbon getaway"  |
| Carlos Ruiz   | `carlos@tripmate.com` | `Demo-2026` | Regular user  | 3, one of them ("Andalusia route") with 3 activities                                                                                   | "Andalusia route" |
| Laura Pérez   | `laura@tripmate.com`  | `Demo-2026` | Regular user  | 2, one of them ("Weekend in Porto") with 4 activities, with its third day left empty                                                   | None              |

- **Public itineraries:** five trips of three authors are published, so the home page carousel and the "Viajes públicos" page show them to everyone, newest first ("Roma en cinco días" first). A trip is published only when the sample data creates it, so a trip that somebody unpublished stays unpublished after a restart.
- **No invitations or participants:** every trip starts with only its creator. To try them, invite another sample user from the trip page (see [Emails](#emails)) and accept the invitation as that user.

A trip that already has activities is never modified, so restarting the application does not duplicate or overwrite anything.

## Running with and without sample data

With sample data (default): run the commands above.

Without sample data, for an empty application that only has the administrator:

```bash
SAMPLE_DATA=false docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest up -d --yes
```

On Windows PowerShell: `$env:SAMPLE_DATA="false"; docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest up -d --yes`.

`SAMPLE_DATA` is read when the application starts and it only adds data. To go from sample data to an empty database, delete the data first (see below). Without sample data there are no public itineraries until a user publishes one of their trips.

## Emails

When the creator of a trip invites someone (the "Invitaciones" section of the trip page), the application sends an email in Spanish to that address: who invites, which trip, and a link `{APP_PUBLIC_URL}/invitations/{token}` to answer the invitation. The link opens the invitation page, where the invited person accepts or rejects (after logging in or registering).

The invitation is saved first and the email is sent afterwards, in the background. If the email cannot be sent (the mail server is down, the password is wrong, the address is refused) the invitation is still created and stays pending, the error is written to the log of the application (`... could not be sent (MailAuthenticationException)`, with the invitation number and the kind of error, never the address or the link) and the email is **not retried**. To see the log: `docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest logs app`.

### Seeing the emails: the test inbox

You do not need an email account to try invitations. The Compose file also starts **Mailpit**, a test mail server that catches every email the application sends: nothing leaves your machine, so no real person receives anything. Open its inbox at **http://localhost:8025** (port 8025 must be free). The inbox is published only on your own computer (`127.0.0.1`), because the emails contain the links of the invitations: on a server you cannot open it from another machine, so use a real SMTP server there (see below).

To try it, log in as Ana (`ana@tripmate.com`, `Demo-2026`), open one of her trips, type any email in "Invitar por email" and press "Enviar invitación". The invitation appears in the list as "Pendiente" and the email appears in the Mailpit inbox in about a second. The link in it opens the invitation page of the application (the default `APP_PUBLIC_URL` is `https://localhost`): log in or register with that email and accept or reject it.

Mailpit keeps the emails only while its container exists: `down` deletes them (see [Stopping and resetting](#stopping-and-resetting)).

### Email settings

All of them are environment variables with a default, and the defaults send everything to Mailpit:

| Variable             | Default                              | Description                                                                                                                                            |
| -------------------- | ------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `MAIL_HOST`          | `mailpit`                            | SMTP server. `smtp.gmail.com` for Gmail                                                                                                                |
| `MAIL_PORT`          | `1025`                               | SMTP port. `587` for Gmail                                                                                                                             |
| `MAIL_USERNAME`      | empty                                | Account that sends the emails (the full address in Gmail)                                                                                              |
| `MAIL_PASSWORD`      | empty                                | Password of the account. In Gmail, an _app password_, never the normal password                                                                        |
| `MAIL_SMTP_AUTH`     | `false`                              | `true` if the server asks for `MAIL_USERNAME` and `MAIL_PASSWORD`                                                                                      |
| `MAIL_SMTP_STARTTLS` | `false`                              | `true` to encrypt the connection with STARTTLS                                                                                                         |
| `MAIL_FROM`          | `TripMate <no-reply@tripmate.local>` | Sender shown in the emails. Gmail replaces it with the account itself, so use the same address                                                         |
| `APP_PUBLIC_URL`     | `https://localhost`                  | Address that the links in the emails start with. It must be reachable from where the email is read (see [below](#links-that-work-from-another-device)) |

### Sending real emails with Gmail

To send the invitations to real addresses through Gmail:

1. **Use a dedicated Google account** for TripMate, not your personal one: its password will be stored in a file on your machine, and Gmail limits how many emails an account may send per day (about 500 for a normal account).
2. **Turn on 2-step verification** in that account (Google Account → Security). Google only offers app passwords when it is on.
3. **Create an app password**: in the same Security page, search for _App passwords_, create one named `TripMate` and copy the 16 characters it shows (without the spaces). It is shown only once. It works only for this use and can be revoked at any time without changing the account password.
4. **Put the values in a `.env` file** in the folder where you run the Docker command. This file holds a secret: **never commit it**. The `.gitignore` of the repository ignores `.env` and `.env.*`; if you work in another folder or repository, check that it is ignored before the first commit (`git check-ignore -v .env` prints the rule that ignores it).

   ```properties
   MAIL_HOST=smtp.gmail.com
   MAIL_PORT=587
   MAIL_USERNAME=your-tripmate-account@gmail.com
   MAIL_PASSWORD=xxxxxxxxxxxxxxxx
   MAIL_SMTP_AUTH=true
   MAIL_SMTP_STARTTLS=true
   MAIL_FROM=TripMate <your-tripmate-account@gmail.com>
   APP_PUBLIC_URL=https://localhost
   ```

   Port 587 with STARTTLS is the one Gmail uses for applications. Replace the account and the password with yours; do not use quotes.

5. **Start the application with that file** (it needs a version of the application that has the invitation emails, 0.2 or later):

   ```bash
   docker compose --env-file .env -f oci://docker.io/rubenruiz7/tripmate-compose:latest up -d --yes
   ```

   `--env-file` makes Compose read the file whatever the Compose file is, so do not rely on it being picked up by itself. The Mailpit container still starts, but nothing is sent to it while `MAIL_HOST` is `smtp.gmail.com`.

6. **Check it**: invite an address you can read. If the email does not arrive within a minute, look at the log of the application (command above): `MailAuthenticationException` means that Gmail refused the account or the app password (a wrong password, 2-step verification off, or the password was revoked), and `MailSendException` that the server could not be reached (no internet, a firewall blocking port 587, or a wrong `MAIL_HOST` or `MAIL_PORT`). Also look in the spam folder.

The values only have to be in the environment when the application starts: after changing the file, run the same command again to recreate the `app` container.

### Links that work from another device

The link of an email starts with `APP_PUBLIC_URL`, and the default `https://localhost` means "this computer" for whoever opens it. The link therefore works from the same computer where TripMate runs, but **from another device (a phone, another computer) it only works once `APP_PUBLIC_URL` points to a public address** that the device can reach, for example `https://tripmate.example.com` or the public address of the server (see [Deploying on an external server](#deploying-on-an-external-server)), with port 443 open. Set it in the `.env` file or in the environment before the command, without a trailing path:

```properties
APP_PUBLIC_URL=https://tripmate.example.com
```

The link of an invitation is written when it is created and the email is not sent again, so set `APP_PUBLIC_URL` before inviting: an invitation created with the default address keeps a link to `localhost`. The certificate of the application is self-signed unless you provide your own, so the browser also warns about it when it opens the link.

## AI

The AI features use a model (Google Gemini): from the itinerary of a trip, "Proponer con IA" (the creator and the participants) proposes activities and "Reorganizar con IA" (the creator) moves the existing ones. Nothing is saved until it is accepted. **No key is needed to run the application:** without one it works with a fake provider, which proposes three fixed activities, reorganizes by moving the activities with conflicts to the last day of the trip, and sends nothing outside your machine.

### AI settings

| Variable     | Default                 | Description                                                |
| ------------ | ----------------------- | ---------------------------------------------------------- |
| `AI_API_KEY` | empty                   | Key of the Google Gemini API. Empty uses the fake provider |
| `AI_MODEL`   | `gemini-3.5-flash-lite` | Gemini model that answers; used only when there is a key   |

### Using Google Gemini

1. **Create an API key** in [Google AI Studio](https://aistudio.google.com/apikey).
2. **Put it in a `.env` file** in the folder where you run the Docker command. The key is a secret: **never commit this file** (the `.gitignore` of the repository ignores `.env` and `.env.*`; elsewhere, check it with `git check-ignore -v .env`).

   ```properties
   AI_API_KEY=your-api-key
   ```

3. **Start the application with that file** (version 1.0 or later):

   ```bash
   docker compose --env-file .env -f oci://docker.io/rubenruiz7/tripmate-compose:latest up -d --yes
   ```

4. **Check it**: the log of the application (`docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest logs app`) has the line `AI provider: Gemini (model ...)`. Without a key it says `AI provider: fake (AI_API_KEY is empty)`.

The free tier of Gemini has limits per minute and per day that depend on the model and that Google changes; the current ones can be checked in Google AI Studio. When the quota runs out, the API of TripMate answers **429** and does not retry by itself.

## Telegram

Each user can connect their Telegram account to TripMate, and the creator of a trip can create its Telegram group. The participants receive its invite link in a private message, and the group is told about the changes of the trip. **No bot is needed to run the application:** without a token it works without Telegram and never contacts it.

### Telegram settings

| Variable                | Default | Description                                                                                             |
| ----------------------- | ------- | ------------------------------------------------------------------------------------------------------- |
| `TELEGRAM_BOT_TOKEN`    | empty   | Token of your bot. Empty turns the Telegram bot off                                                     |
| `TELEGRAM_BOT_USERNAME` | empty   | Username of your bot, without the `@` (the links to the bot use it; if empty, Telegram is asked for it) |

### Creating the bot

1. **Create the bot** in Telegram: open a chat with [@BotFather](https://t.me/BotFather), send `/newbot` and answer the two questions (a name and a username that ends in `bot`). BotFather answers with the **token** (something like `123456789:AA...`) and the username.
2. **Put both in a `.env` file** in the folder where you run the Docker command. The token is a secret: anyone who has it controls the bot, so **never commit this file** (the `.gitignore` of the repository ignores `.env` and `.env.*`; elsewhere, check it with `git check-ignore -v .env`). If it leaks, ask BotFather for a new one with `/revoke`.

   ```properties
   TELEGRAM_BOT_TOKEN=your-token
   TELEGRAM_BOT_USERNAME=your_bot
   ```

3. **Start the application with that file**, as in [Using Google Gemini](#using-google-gemini) (the same `.env` can hold the variables of both):

   ```bash
   docker compose --env-file .env -f oci://docker.io/rubenruiz7/tripmate-compose:latest up -d --yes
   ```

4. **Check it**: the log of the application has the line `Telegram bot: enabled (@your_bot)`. Without a token it says `Telegram bot: disabled (TELEGRAM_BOT_TOKEN is empty)`, and with a token that Telegram does not accept, an error that says so; the application starts in every case. If the username in `.env` is not the one of the bot, the log has a warning with both.

**Only one instance can use a token at the same time.** Telegram lets a single program receive the messages of a bot. If a second instance starts with the same token (for example, the application of Docker and another one run from the source code), both log a warning about a conflict and take turns. Use another bot for each instance, or stop the other one.

### Connecting your account

With the bot enabled, try it with a regular user (the administrator has no Telegram connection):

1. Log in, open **Mi perfil** and press **Conectar Telegram** in the "Telegram" card. Telegram opens in a new tab; if the browser blocks it, use "Abrir el enlace".
2. Open the link in **Telegram Desktop**, or on your phone (send yourself the link, for example to your "Saved Messages"), and press **Iniciar**. The bot answers that the account is connected. The application can stay on `https://localhost`: the bot asks Telegram for new messages, so nothing has to reach your computer from outside.
3. Back in the profile, press **Comprobar conexión**: the card says "Telegram conectado". **Desconectar** removes the connection.

The link works once and expires in 15 minutes; **Conectar Telegram** makes a new one.

### Creating the group of a trip

With the bot enabled and your account connected (see above), as the creator of a trip:

1. Open the trip and press **Crear grupo de Telegram** in the "Telegram" block. Telegram opens in a new tab; if the browser blocks it, use "Abrir el enlace".
2. In Telegram, **create the group first**, then choose it in the list that Telegram shows, add the bot and accept making it an administrator. Use the same Telegram account that you connected. The bot welcomes the group with the name of the trip.
3. Back on the trip, press **Comprobar**: the block says "Grupo de Telegram vinculado".

**If Telegram says "could not add user" the first time**, open the link again ("Abrir el enlace") and choose the same group: it works the second time. Telegram turns a new group into a supergroup while adding the bot as an administrator, and fails before it sends the `/start` message with the code, so nothing is linked until the second try.

If the bot was added without being an administrator, it asks for it; make it one, with the permission to invite users. Removing the bot from the group unlinks it from the trip, and then you can create the group again. The link works once and expires in 15 minutes.

### Receiving the group by Telegram

The participants of a trip with a connected account get a private message from the bot with the invite link of the group and a link to the trip. You need two TripMate users, each connected to a **different** Telegram account: the creator does not get the message.

1. As the creator, connect your account and create the group of a trip (see above).
2. Log in as the second user, for example in a private window, and connect their account from **Mi perfil** (see [Connecting your account](#connecting-your-account)).
3. As the creator, invite the email of the second user in the "Invitaciones" section of the trip.
4. As the second user, accept the invitation. The bot sends them the message in their private chat.

Accepting first and creating the group afterwards works too: the message is sent to the participants when the group is linked. It is only sent at those two moments, so a user who connects Telegram later does not get it. The link to the trip starts with `APP_PUBLIC_URL` (see [Links that work from another device](#links-that-work-from-another-device)): with the default `https://localhost` it only works on the computer that runs the application, and Telegram may not show it as a link.

### Trip changes in the group

With the bot enabled, your account connected and the group of a trip created (see above), change something in that trip and read the group:

1. **Dates:** edit the trip and change its start or end date. Changing only the name or the description sends nothing.
2. **Itinerary:** add, edit or delete an activity.
3. **Participants:** with the second user of the previous section, leave the trip or, as the creator, remove them. Accepting a new invitation tells the group too.

Each change sends one message in Spanish, with a link to the trip. A trip without a group gets nothing.

## Stopping and resetting

```bash
# Stop the application, keeping the data (the next "up" finds the same data)
docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest down

# Stop and delete all the data (users, trips and images)
docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest down -v
```

## Upgrading from a previous version

**From 0.2 to 1.0** the data is kept. Back up the database first, stop the application **without `-v`** and start the new version; it uses the same volume and updates the database by itself at start-up:

```bash
docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:0.2 down
docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:1.0 up -d --yes
```

If you set variables to run 0.2 (for example `MYSQL_ROOT_PASSWORD`), set the same ones for 1.0: the database keeps the password it was created with. To use Gemini or your bot, add `--env-file .env` to the second command. The AI and Telegram data start empty.

Version 1.0 also moves the database from MySQL 9 to MySQL 26.10. The first start upgrades the data files of the volume in place, so a volume cannot go back to the 0.2 version afterwards. The schema is updated by Flyway, which logs a warning that MySQL 26.10 is newer than the latest version it has been verified with; the migrations run normally.

**From 0.1**, start release 0.2 once on the data, wait until the application is ready, and then upgrade to 1.0 as above. Version 1.0 cannot start directly on a 0.1 database.

## Deploying on an external server

The same commands run the application on any server with Docker, for example a Linux virtual machine.

1. Install Docker Engine and the Docker Compose plugin (see [Requirements](#requirements)).
2. Open port **443** (TCP) in the firewall of the server, and make sure nothing else uses it.
3. Replace the development secrets, because the defaults are public. Set them as environment variables before the command:

   | Variable                                      | What to set                                                                                                                                          |
   | --------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------- |
   | `ADMIN_PASSWORD_HASH`                         | BCrypt hash of the administrator password. Create it with `docker run --rm httpd:2 htpasswd -bnBC 10 "" 'my-password' \| tr -d ':\n'`                |
   | `JWT_SECRET`                                  | A new key, with `openssl rand -base64 32`                                                                                                            |
   | `MYSQL_ROOT_PASSWORD`                         | A private password for the database                                                                                                                  |
   | `SAMPLE_DATA`                                 | `false`, so there are no accounts with a known password                                                                                              |
   | `ADMIN_EMAIL`                                 | Optional: the email of the administrator                                                                                                             |
   | `APP_PUBLIC_URL`                              | The public address of the server, for example `https://tripmate.example.com`: the links in the invitation emails and Telegram messages start with it |
   | `MAIL_*`                                      | Optional: the SMTP server that sends the invitation emails, instead of the test inbox. See [Emails](#emails)                                         |
   | `AI_API_KEY`                                  | Optional: the key of Google Gemini, in a `.env` file (see [AI](#ai))                                                                                 |
   | `TELEGRAM_BOT_TOKEN`, `TELEGRAM_BOT_USERNAME` | Optional: your bot, in a `.env` file (see [Telegram](#telegram))                                                                                     |

4. Run the application (add `--env-file .env` if you use the file above):

   ```bash
   export ADMIN_PASSWORD_HASH='<hash>' JWT_SECRET='<key>' MYSQL_ROOT_PASSWORD='<password>' SAMPLE_DATA=false
   docker compose -f oci://docker.io/rubenruiz7/tripmate-compose:latest up -d --yes
   ```

   Use single quotes: a BCrypt hash contains `$` characters that the shell would expand otherwise.

5. Open `https://<address of the server>/`. The image includes the same self-signed certificate as the development environment, so the browser warns about it. For a real domain, provide a certificate: create a PKCS12 keystore with it, mount it in the `app` container with a Compose override file and set `SSL_KEYSTORE=file:/path/in/the/container/keystore.p12` and `SSL_KEYSTORE_PASSWORD`.

Every variable, with its default value, is described in the [development guide](development-guide.md#docker-deployment). The data of the database is kept in the Docker volume `db-data`, so back it up (or use `down` without `-v`) before upgrading to another version.
