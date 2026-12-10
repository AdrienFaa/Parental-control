"""Assemble le cloud-init de l'instance à partir des fichiers de ce dossier (sans secret)."""
import pathlib
import sys

here = pathlib.Path(__file__).parent


def block(path: str, content: str, perms: str) -> str:
    body = "\n".join("      " + line for line in content.splitlines())
    return f"  - path: {path}\n    permissions: '{perms}'\n    content: |\n{body}\n"


files = [
    block("/opt/relais/compose.yml", (here / "compose.yml").read_text(), "0644"),
    block("/opt/relais/Caddyfile", (here / "Caddyfile").read_text(), "0644"),
    block("/opt/relais/start.sh", (here / "start.sh").read_text(), "0755"),
    block("/etc/systemd/system/relais.service", (here / "relais.service").read_text(), "0644"),
]

cloud_init = (
    "#cloud-config\n"
    "package_update: true\n"
    "write_files:\n" + "".join(files) +
    "runcmd:\n"
    "  - curl -fsSL https://get.docker.com | sh\n"
    "  - systemctl daemon-reload\n"
    "  - systemctl enable --now relais.service\n"
)
sys.stdout.write(cloud_init)
