FROM python:3.11-slim
WORKDIR /srv/zulfiqar
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
COPY run.py ./run.py
ENV SYNC_GATEWAY_DB=/var/lib/zulfiqar/sync_gateway.sqlite3
ENV ADMIN_SECURITY_DB=/var/lib/zulfiqar/admin_security.sqlite3
EXPOSE 8000
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
