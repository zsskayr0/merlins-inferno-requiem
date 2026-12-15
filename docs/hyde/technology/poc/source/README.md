# Bancada temporária de malhas — código e reprodução

Este código é opt-in e não faz parte dos source sets ou dependências normais do mod. Não representa o modelo artístico do Hyde. Registra somente `mesh_poc:probe`, cria um mundo plano novo em diretório de teste, fotografa duas poses e encerra o cliente. Não abre saves do usuário.

A execução no Minecraft foi expressamente autorizada pelo usuário nesta investigação. Em outra sessão, respeitar a regra do workspace: não iniciar cliente/servidor/GameTest sem autorização aplicável.

## Modos

- `baseline`: apenas GeckoLib atual; malhas ignoradas, cubos e planos preservados.
- `scoped`: registra fábrica para o namespace `mesh_poc`; híbrido e membrana local de duas âncoras, sem nova biblioteca.
- `external`: adiciona apenas nesta invocação o JAR GeckoMesh NeoForge 1.1 da cópia oficial do repositório; reproduz a falha documentada com GeckoLib 4.8.4.

Comandos a partir da raiz, após autorização de execução:

```powershell
./gradlew.bat --offline --no-configuration-cache -I docs/hyde/technology/poc/source/poc.init.gradle runMeshPocClient -PmeshPocMode=baseline
./gradlew.bat --offline --no-configuration-cache -I docs/hyde/technology/poc/source/poc.init.gradle runMeshPocClient -PmeshPocMode=scoped
```

O modo externo espera `tmp/hyde-mesh-poc/vendor/geckomesh/release-jars/geckomesh-neoforge-1.20.4-1.21.11-1.1.jar`, do commit oficial `a4e7bb85fed67603358b5918c52521ee58ce010c`, com SHA-256 `3b85e505b47861ac1682161e98c939339f83782e8b8ecf42c4ea849c25a110ca`. O binário não é distribuído neste diretório.

`src/main/java/poc/ScopedMeshFactory.java` é experimental: preserva o bake nativo e acrescenta as faces do `poly_mesh`, usando UV normalizado e coordenadas achatadas no fixture. Não é um loader de produção completo. `MembraneProbe.java` testa cinco vértices, duas âncoras e três triângulos com faces reversas; usa alocações por quadro para clareza e não deve ser promovido ao renderer final sem revisão.

`MeshPoc.java` fixa a câmera, registra amostras de animação e CPU, cria um armor stand com a Ebony existente e usa o framebuffer real para PNG. As cores são diagnósticas, não texturas de produção. A bancada não certifica compatibilidade de todo o modpack, Forge 1.20.1, shaders ou armaduras futuras do Hyde.

As capturas/JSON/logs finais estão nos diretórios irmãos `baseline`, `scoped` e `external`. Há diretórios/saves temporários em `build/hyde-mesh-poc`, fora de `run/saves`.
