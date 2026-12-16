FROM node:24-alpine AS build
WORKDIR /src/web
COPY web/package.json web/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --ignore-scripts
COPY contracts/openapi /src/contracts/openapi
COPY web ./
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.29-alpine
ENV NGINX_ENVSUBST_FILTER=SIGN_IN_ORIGIN
COPY web/nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /src/web/dist /usr/share/nginx/html
