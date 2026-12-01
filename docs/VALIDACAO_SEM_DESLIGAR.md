# Validação segura sem desligar o ar-condicionado

## Regra inegociável
A fase de descoberta não transmite Power OFF. Todos os quadros Gree candidatos são construídos com Power ON. Não usar uma sequência de liga/desliga para detectar protocolo.

## O que pode ser testado sem interromper o funcionamento
1. Confirmar no Android que há emissor IR e consultar a faixa de portadora suportada.
2. Validar localmente tamanho do quadro, checksum e sequência de pulsos por testes unitários.
3. Com o ar já ligado, transmitir um estado Power ON conservador (Cool, 25 °C, ventilação Auto, sem turbo/sleep).
4. Observar se o aparelho confirma o comando por bip, LED/display ou mudança de estado.
5. Se responder, repetir o mesmo estado uma vez para verificar consistência.
6. Só então testar uma mudança reversível de temperatura (por exemplo, 25 °C para 24 °C) e retornar a 25 °C.
7. Testar modo/ventilação e recursos adicionais individualmente, mantendo Power ON.

## O que não é possível concluir sem receptor IR
O retorno sem erro de ConsumerIrManager.transmit() significa apenas que o Android aceitou o pedido de transmissão. Não confirma que o sensor do ar recebeu o sinal. A confirmação prática deve vir do aparelho (bip/display/alteração observável) ou de um receptor IR externo.

## Como tratar a varredura
- Intervalo inicial: 1,5 s.
- Não repetir automaticamente um candidato sem limite.
- Registrar candidato, horário, frequência, tamanho do quadro, resultado do envio e confirmação manual.
- A pergunta de confirmação deve ser: "O ar respondeu a este comando?".
- A primeira passada inclui YAW1F e YBOFB. YX1FSF fica adiado porque sua identificação depende de uma configuração Econo específica; não será ativada automaticamente durante a busca conservadora.
- Se houver dúvida entre candidato atual e anterior, reenviar apenas o estado Power ON anterior.
- Não apresentar "compatível" antes de confirmação manual.
- Se a unidade estiver desligada, não iniciar testes que possam ligá-la sem consentimento explícito; esta versão é desenhada para teste com a unidade já ligada.

## Limitações desta primeira entrega
O app inicial permite diagnóstico do emissor e envio manual de um quadro Gree Power ON. A varredura contínua em primeiro plano, os perfis persistentes e o controle completo serão adicionados depois da validação de compilação e revisão dos quadros.
