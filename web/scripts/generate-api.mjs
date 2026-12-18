import { execFileSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'

const root = fileURLToPath(new URL('..', import.meta.url))
const cli = fileURLToPath(new URL('../node_modules/openapi-typescript/bin/cli.js', import.meta.url))

for (const service of ['bank', 'notification', 'marketplace', 'assistant']) {
  execFileSync(
    process.execPath,
    [cli, `../contracts/openapi/${service}-service.json`, '-o', `src/shared/api/generated/${service}.d.ts`],
    { cwd: root, stdio: 'inherit' },
  )
}
