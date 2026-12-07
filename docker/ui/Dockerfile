# =============================================================================
#  TaskFlow UI - nginx image (frontend served separately from the API)
# =============================================================================
#  This image demonstrates a "split deployment": the static UI is served by
#  nginx, and nginx reverse-proxies /api and /actuator to the backend container.
#
#  Because the browser only ever talks to nginx, both are on the same origin and
#  no CORS configuration is required at runtime.
#
#  Build (context must be the repository root so `ui/` is visible):
#    docker build -f docker/ui/Dockerfile -t taskflow-ui:1.0.0 .
#
#  Run against a backend published on the host:
#    docker run -p 8081:80 --add-host api:host-gateway taskflow-ui:1.0.0
#  Or simply use docker-compose.yml, which wires both containers together.
# =============================================================================
FROM nginx:1.27-alpine

# Replace the default site configuration (server block + proxy rules).
COPY docker/ui/nginx.conf /etc/nginx/conf.d/default.conf

# Ship the UI exactly as it exists in the repository: no build step, no node.
COPY ui/ /usr/share/nginx/html/

EXPOSE 80

# nginx serves index.html from disk, so a simple GET proves the container works.
HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1/ || exit 1

# The official image already has the correct CMD; kept explicit for clarity.
CMD ["nginx", "-g", "daemon off;"]
