# Pesquisa técnica — Controle Ar

Data da pesquisa: 30/11/2026

Este documento registra decisões de arquitetura e fatos técnicos observados nos repositórios de referência. Não é uma cópia de código desses projetos. A implementação do Controle Ar deve ser própria, testável e validada no POCO F3 e no aparelho de ar-condicionado real.

## Decisões principais

1. Separar o domínio do ar-condicionado do mecanismo Android de transmissão IR.
2. Modelar o ar como estado completo. Alterar temperatura, modo ou ventilação deve atualizar um objeto de estado e gerar um quadro completo válido para o protocolo selecionado.
3. Tratar cada família/variante de protocolo como encoder independente, com testes unitários de bytes e temporizações.
4. Não inferir que o aparelho é Gree a partir do código 21 do Mi Remote. Esse código é apenas uma pista para priorizar candidatos; não identifica por si só o protocolo/modelo interno.
5. Fazer a varredura com candidatos documentados, registrando exatamente o perfil, variante, bytes, frequência e temporizações enviados.
6. O usuário confirma o resultado físico. O sucesso retornado por ConsumerIrManager significa apenas que o Android aceitou a transmissão, não que o ar recebeu o comando.

## Gree — fatos confirmados na IRremoteESP8266

Fontes principais:
- https://github.com/crankyoldgit/IRremoteESP8266/blob/master/src/ir_Gree.h
- https://github.com/crankyoldgit/IRremoteESP8266/blob/master/src/ir_Gree.cpp
- https://github.com/crankyoldgit/IRremoteESP8266/blob/master/src/IRremoteESP8266.h

A implementação consultada declara:
- Estado nativo com 8 bytes (64 bits).
- Portadora de 38 kHz.
- Cabeçalho: mark de 9000 µs e space de 4500 µs.
- Bits: mark de 620 µs; space de 1600 µs para 1 e 540 µs para 0.
- A mensagem é dividida em dois blocos de 4 bytes, com um footer intermediário de 3 bits 010; depois do footer há mark de 620 µs e espaço de mensagem de 19980 µs.
- O último nibble alto contém checksum; o cálculo é compartilhado com a rotina de checksum por bloco Kelvinator na biblioteca.
- O estado inclui campos para modo, energia, ventilador, swing vertical/horizontal, sleep, temperatura, timer, turbo, luz, X-Fan, display, I-Feel, Wi-Fi e econo.
- Modos codificados: Auto=0, Cool=1, Dry=2, Fan=3, Heat=4, Econo=5.
- Ventilação: Auto=0 e níveis 1–3.
- Temperatura Celsius suportada pela implementação: 16–30 °C. Auto força a referência de 25 °C; Dry fixa o ventilador no nível 1.
- A biblioteca distingue três modelos de emulação Gree: YAW1F, YBOFB e YX1FSF. Os nomes de controles remotos listados no cabeçalho não devem ser tratados como uma quantidade equivalente de encoders independentes.
- A configuração do bit de modelo/power e o checksum são normalizados antes do envio; não basta preencher bytes arbitrários.

Importante: os valores acima descrevem a implementação da biblioteca consultada, não provam que o ar do usuário usa Gree. Cada variante precisa passar por validação prática. Não assumir que todos os campos/opções do protocolo estão implementados no aparelho específico.

## Android — ConsumerIrManager

Referência Kotlin consultada:
- https://github.com/rdevz-ph/IR-Remote/blob/main/app/src/main/java/com/rdevzph/irremote/domain/ir/IrTransmitter.kt
- https://github.com/rdevz-ph/IR-Remote/blob/main/app/src/main/java/com/rdevzph/irremote/domain/protocol/IrProtocolEncoder.kt
- https://github.com/rdevz-ph/IR-Remote/blob/main/app/src/main/AndroidManifest.xml

Padrão a adotar:
- Obter ConsumerIrManager por Context.getSystemService.
- Verificar PackageManager.FEATURE_CONSUMER_IR e, principalmente, consultar ConsumerIrManager.hasIrEmitter() antes de oferecer transmissão.
- Consultar carrierFrequencies quando disponível; validar se a frequência pretendida está dentro da faixa reportada pelo aparelho.
- Chamar transmit(frequencyHz, patternUs), onde pattern é IntArray alternando mark/space em microssegundos.
- Validar padrão não vazio, duração positiva, tamanho/limites suportados pelo dispositivo e tratamento de exceções.
- Declarar android.permission.TRANSMIT_IR e android.hardware.consumerir com required=false para que o app continue instalável em aparelhos sem IR, mas bloqueie a função.
- Não usar modo simulado como sucesso real. Emuladores/testes devem deixar explícito que nenhuma transmissão física ocorreu.

Observação: o projeto Kotlin de referência usa arquitetura por interface IrTransmitter e encoders de protocolo. Essa separação é adequada ao Controle Ar; não é necessário adotar toda a stack Compose/Room do projeto.

## Formato intermediário de transmissão

O domínio dos protocolos não deve depender de Android. Cada encoder deve produzir um objeto equivalente a:

- protocolId / variantId
- carrierFrequencyHz
- rawStateBytes (quando aplicável)
- patternUs (IntArray alternando mark/space)
- repeatPolicy
- checksum/status de validação
- descrição técnica e versão da referência

O adaptador Android recebe esse objeto e chama ConsumerIrManager. Guardar separadamente os bytes do estado e o padrão de pulsos facilita testes, diagnóstico e futuras fontes de transmissão.

## RAW, Pronto, LIRC e aprendizado

Referências adicionais:
- https://github.com/iodn/android-ir-blaster
- https://github.com/0x1c1101/iredroid
- https://github.com/Huerte/RemoteCloner-Android
- https://github.com/jayanttyson/ESP32-Truly-Universal-Remote

RAW deve ser tratado como uma sequência de durações mark/space, não como um protocolo decodificado. Para importação futura, manter parsers isolados por formato (por exemplo, Pronto, LIRC e Flipper .ir), normalizar unidades e validar alternância, frequência, limites e integridade. O recurso de aprendizado por receptor IR não pode ser prometido no POCO F3: o emissor Consumer IR não implica a existência de receptor IR no telefone. Na ausência de hardware de recepção, aprendizado terá de vir de arquivo/importação ou de equipamento externo; o microfone não substitui um receptor IR.

## Outros protocolos de ar-condicionado

Fontes de consulta:
- https://github.com/crankyoldgit/IRremoteESP8266/tree/master/src
- https://github.com/Frozen-IoT/ESP_Daikin_AC_Controller
- https://github.com/mnaza/condition-control

A IRremoteESP8266 contém implementações específicas por fabricante/família (incluindo Gree, Daikin, Carrier e Midea). Cada uma pode ter comprimento, blocos, checksums, portadora, timings e semântica diferentes. Não converter um estado genérico diretamente em bytes de outro protocolo sem consultar o encoder correspondente e seus testes.

O projeto Daikin citado demonstra persistência de estado operacional (power, temperatura, modo, fan e timer), mas seu firmware/ponte não deve ser tratado como especificação do protocolo IR. O repositório condition-control é uma ponte para outro aparelho e serve como referência contextual, não como encoder Android pronto.

## Arquitetura proposta

- domain/model: AcState, AcCapabilities, AcProfile, ProtocolCandidate.
- domain/protocol: AcProtocolEncoder, GreeEncoder e futuros encoders independentes.
- domain/scan: sequência de candidatos, checkpoint, anterior/atual, pausa/retomada e confirmação humana.
- data: perfis e histórico de diagnóstico local.
- platform/ir: AndroidIrTransmitter (ConsumerIrManager).
- feature/remote: controles de temperatura/modo/fan/swing e recursos suportados.
- feature/diagnostics: frequência, duração, quantidade de pulsos, candidato, bytes e resultado informado pelo usuário.

A varredura inicial deve priorizar quadros de estado completos com Power=ON. O fluxo precisa permitir confirmar o candidato atual ou o anterior, pular, voltar, repetir, pausar e retomar. Após confirmação, enviar novamente o estado salvo como validação.

## Plano de testes

1. Testes determinísticos para bytes Gree, bits de modelo, checksum e limites de temperatura/modo/fan.
2. Testes de conversão bytes -> pulsos: quantidade, alternância mark/space, cabeçalho, footer, gap e frequência.
3. Testes do adaptador com transmissor falso, sem alegar sucesso físico.
4. Teste de capacidade do POCO F3 em tempo de execução e consulta da faixa de portadora.
5. Teste físico de candidatos, anotando resultado humano e repetindo o comando de validação.
6. Só então habilitar funções avançadas na interface, respeitando as capacidades reais confirmadas do aparelho.

## Licenças e reutilização

Os repositórios têm licenças e condições próprias. Esta pesquisa registra fatos técnicos e links; não copia implementação. Antes de portar qualquer trecho, verificar a licença do arquivo/projeto de origem e preservar avisos exigidos. Em especial, IRremoteESP8266 declara GPL-3.0; não incorporar código derivado sem avaliar compatibilidade de licenciamento com a distribuição pretendida.
