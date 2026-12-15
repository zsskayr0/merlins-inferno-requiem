# Hyde · Motion 04

## Contrato dos clipes

Todos usam o prefixo `animation.hyde.`. As durações abaixo estão em segundos a 1×.

| Nome | Duração | Reprodução |
| --- | ---: | --- |
| swim | 0,90 | loop |
| swim_idle | 2,40 | loop |
| climb | 0,40 | loop |
| climb_idle | 3,20 | loop |
| climb_down | 0,40 | loop |
| climb_left, climb_right | 0,35 | loop |
| dry_idle | 1,65 | uma vez |
| dry_trot | 1,30 | uma vez, dois ciclos de trote |
| dry_run | 1,10 | uma vez, dois ciclos de corrida |
| dry_sprint | 1,35 | uma vez, três ciclos de disparada |
| exhausted_extreme | 2,20 | loop |

A escalada usa o referencial local das patas. A rotação de 90° na parede pertence ao renderer. A 0,30 bloco por tick na vertical, o ciclo percorre 38,4 unidades do modelo. A 0,18 bloco por tick para os lados, percorre 20,16 unidades.

As secagens são clipes completos. Para manter os contatos durante a troca, entrar e sair na fase zero da passada ou preservar a fase equivalente. Usar a mesma cadência da marcha original. `exhausted` continua disponível sem alterações.
