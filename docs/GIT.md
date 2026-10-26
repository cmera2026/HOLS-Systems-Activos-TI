# Trabajo con Git en HOLS Activos

Guía corta de cómo versionamos el proyecto (Sesión 11: Git & GitHub).

## Ramas (GitFlow)

| Rama | Para qué |
|---|---|
| `main` | Versión estable, la que se entrega. Cada entrega lleva un tag (`v1.0`, `v1.1`…). |
| `develop` | Integración: aquí se juntan las funcionalidades terminadas. |
| `feature/<nombre>` | Una rama por funcionalidad. Sale de `develop` y vuelve a `develop` con `merge`. |
| `hotfix/<nombre>` | Corrección urgente de algo que ya está en `main`. |

## Flujo de una funcionalidad

```bash
git checkout develop
git checkout -b feature/reporte-garantias   # 1. rama nueva
# ... editar código ...
git status                                  # 2. ver qué cambió
git add .                                   # 3. preparar (staging)
git commit -m "feat: reporte de garantías"  # 4. guardar la versión
git checkout develop
git merge --no-ff feature/reporte-garantias # 5. integrar
```

Para una entrega: `git checkout main`, `git merge --no-ff develop` y `git tag -a v1.1 -m "..."`.

## Mensajes de commit

| Prefijo | Cuándo |
|---|---|
| `feat:` | Funcionalidad nueva |
| `fix:` | Corrección de un error |
| `docs:` | Documentación |
| `test:` | Pruebas |
| `chore:` | Configuración o mantenimiento |

## Lo que nunca se sube

El `.gitignore` deja fuera:

- `.env`: tiene la contraseña de la BD y la clave JWT. Se usa `.env.example` como plantilla.
- `target/`: lo genera Maven al compilar.
- `logs/` y `almacenamiento/`: se crean al ejecutar la aplicación.
- `presentacion/`: PPT y videos, que pesan mucho y no son código.

## Comandos útiles

```bash
git log --oneline --graph --all   # historial con ramas
git diff develop                  # diferencias con develop
git revert <id>                   # deshacer un commit sin borrar historial
```

## Subir a GitHub

```bash
git remote add origin https://github.com/<usuario>/HOLS-Systems-Activos-TI.git
git push -u origin main develop --tags
```
