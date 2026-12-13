FROM python:3.11-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

WORKDIR /app

# Utilizator fără privilegii; deține doar directorul de artefacte (singurul în care se scrie)
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin resq

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app ./app
COPY training ./training

RUN mkdir -p /app/artifacts && chown resq:resq /app/artifacts
USER resq

# Antrenare inițială deterministă (date simulate cu seed fix) la construirea imaginii.
# Fișierele rezultate aparțin utilizatorului resq; un volum Docker cu nume, gol la primul
# `docker compose up`, este populat automat din acest director (cu aceleași permisiuni).
RUN python -m training.antreneaza

EXPOSE 8000

# Fără curl în imaginea slim: verificarea folosește biblioteca standard Python.
# /health e public (nu cere X-Internal-Token) și răspunde 200 și în starea "degraded".
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
    CMD ["python", "-c", "import sys, urllib.request; sys.exit(0 if urllib.request.urlopen('http://127.0.0.1:8000/health', timeout=4).status == 200 else 1)"]

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
