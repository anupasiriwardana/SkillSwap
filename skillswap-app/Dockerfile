# ---- Build ---------------------------------------------------------------
FROM node:22-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY . .
RUN npm run build

# ---- Serve ---------------------------------------------------------------
FROM nginx:1.30-alpine
# Install Alpine security fixes released after the base image was built
RUN apk upgrade --no-cache
# When the container starts, nginx fills in ${API_URL}. The default suits docker compose.
COPY nginx.conf /etc/nginx/templates/default.conf.template
ENV API_URL=http://api:8080
COPY --from=build /app/dist /usr/share/nginx/html

# The commit this image was built from, shown at /version.txt
ARG APP_COMMIT=unknown
RUN echo "$APP_COMMIT" > /usr/share/nginx/html/version.txt

EXPOSE 80
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO- http://127.0.0.1/ >/dev/null || exit 1
