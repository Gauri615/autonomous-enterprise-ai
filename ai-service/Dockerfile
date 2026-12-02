FROM python:3.12-slim
ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1
WORKDIR /app
COPY pyproject.toml ./
COPY app app
RUN pip install --no-cache-dir .
RUN groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --home-dir /app app
USER 10001:10001
EXPOSE 8090
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD python -c "import os,ssl,urllib.request; c=ssl.create_default_context(cafile=os.environ['AI_SERVICE_CA_FILE']); urllib.request.urlopen('https://ai-service:8090/health/live',context=c,timeout=3).read()"
CMD ["python", "-m", "app"]
