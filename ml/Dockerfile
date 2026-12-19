FROM python:3.11-slim
WORKDIR /app
# CPU-only torch keeps the image ~1 GB smaller than the default CUDA build
RUN pip install --no-cache-dir torch --index-url https://download.pytorch.org/whl/cpu
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY cognitrend_ml ./cognitrend_ml
# Train at build time so the image is self-contained and reproducible (~10 s on a laptop)
RUN python -m cognitrend_ml.train --out artifacts
ENV ARTIFACT_DIR=/app/artifacts
EXPOSE 8000
CMD ["uvicorn", "cognitrend_ml.service:app", "--host", "0.0.0.0", "--port", "8000"]
