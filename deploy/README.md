# Putting the server on a VPS

Locally the server runs on your own computer and Docker holds only the database and Mailpit
(see `server/compose.yaml`). Here everything runs in Docker: the server, and the database next to it.
Mailpit is gone - on a real machine the emails go through a real mail server.

Nothing is built on the VPS. A VPS this small cannot build it: Gradle alone wants more memory than
the whole machine has. **GitHub Actions builds the image** after every merge to `main` and puts it in
GitHub's registry, and the VPS only pulls it.

```
merge to main  ->  GitHub Actions  ->  ghcr.io/agataslusarczyk/bookworms-server:latest  ->  docker compose pull
```

## What the machine has to have

Docker with the compose plugin, and enough memory for a JVM and Postgres side by side. The server
asks for about 300 MB on its own, so **1 GB of RAM is the sensible minimum** - on mikr.us that is
plan 2.1, which is also the cheapest one where Docker works at all.

## The first run

Everything happens in one folder on the server, and only two files are needed there - they are not
pulled from git, you copy them yourself:

```
scp deploy/compose.yaml deploy/.env.example <user>@<server>:~/bookworms/
```

On the server, make the real `.env` out of the example and fill it in (`.env.example` says what each
line is for; `JWT_SECRET` and `POSTGRES_PASSWORD` want long random text):

```
cd ~/bookworms
mv .env.example .env
nano .env
```

The image is public, so nothing needs logging in to. Start it:

```
docker compose up -d
```

The database makes itself on the first start, and Flyway makes the tables inside it. Check that the
server came up - it answers 401, because it is asking who you are, and that is exactly what it should
do with no token:

```
curl -i http://127.0.0.1:8080/
```

## A new version

```
docker compose pull && docker compose up -d
```

That is the whole update: the ready image comes down, the container is made anew, the data stays -
the database and the pictures live on volumes (`postgres-data` and `bookworms-uploads`), not inside
the container.

## HTTPS and the address for the app

The server listens on `127.0.0.1:8080`, so from the outside nobody reaches it directly. The way in is
the VPS's own proxy with a subdomain and a certificate (mikr.us gives one for free) - point it at
port 8080 on the machine itself.

The app on the phone must then know that address: today `API_BASE_URL` in
`android/app/build.gradle.kts` is set to `http://localhost:8080/` for every build, which only works
over a USB cable. Before the first release build it has to be split, so `debug` keeps `localhost` and
`release` gets the real `https://...` address. Plain HTTP would not work anyway -
`network_security_config.xml` allows it only for `localhost`.

## What to watch

```
docker compose logs -f server
docker stats
```

If the server restarts in a loop right after an update, the logs almost always say one of two things:
a Flyway migration that did not go through, or `.env` missing a value.
