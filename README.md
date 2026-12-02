# Alarmes Intervalo (Redmi 9 / MIUI)

App Android que cria alarmes **dentro do Relógio da Xiaomi**, entre um horário de
início e um de término, com intervalos de 30 e 20 minutos.

## O que o app faz

- **Começar às / Parar às**: escolha os horários (se o término for menor que o
  início, o app entende que passa da meia-noite).
- **Intervalo**:
  - Alternado 30 → 20 → 30… (ex.: 08:00, 08:30, 08:50, 09:20, 09:40…)
  - Alternado 20 → 30 → 20…
  - A cada 30 min
  - A cada 20 min
- **Criar alarmes no Relógio**: envia cada alarme ao Relógio da Xiaomi
  (pacote `com.android.deskclock`) com o rótulo `Intervalo HH:MM`, sem repetição.
- **Cancelar alarmes criados**: pede ao Relógio para desligar só os alarmes com o
  rótulo `Intervalo …`. Seus outros alarmes não são tocados.
- **Abrir Relógio da Xiaomi**: atalho para conferir ou excluir manualmente.

## Como gerar o APK

### Opção A — Android Studio (mais simples)
1. Instale o [Android Studio](https://developer.android.com/studio).
2. *File > Open* e escolha a pasta `AlarmesIntervalo`.
3. Aguarde o Gradle sincronizar e use *Build > Build App Bundle(s) / APK(s) > Build APK(s)*.
4. O APK fica em `app/build/outputs/apk/`.

### Opção B — GitHub (sem instalar nada)
1. Crie um repositório no GitHub e envie esta pasta.
2. A aba **Actions** roda o workflow "Gerar APK" sozinha.
3. Ao terminar, baixe o artefato `AlarmesIntervalo-apk` (um .zip com o APK).

### Opção C — linha de comando (com Android SDK instalado)
```
./gradlew assembleRelease
```

## Instalar no Redmi 9
1. Copie o APK para o celular e toque nele.
2. Permita "Instalar apps desconhecidos" para o app que abriu o arquivo.
3. Se o MIUI mostrar o aviso de segurança, toque em "Instalar mesmo assim".

## Observações sobre o MIUI
- **Criar** usa o intent oficial `AlarmClock.ACTION_SET_ALARM`, que o Relógio da
  Xiaomi aceita. O app envia um alarme a cada 0,8 s para o Relógio não perder nenhum.
- **Cancelar** usa `AlarmClock.ACTION_DISMISS_ALARM` buscando pelo rótulo. Algumas
  versões do Relógio da Xiaomi ignoram esse pedido. Se após cancelar algum alarme
  "Intervalo" continuar ativo, exclua pelo Relógio (segure um alarme > selecione
  os demais > Excluir). O botão "Abrir Relógio" leva direto para lá.
- Os alarmes são de uma vez só (não repetem). Para usar de novo no dia seguinte,
  basta criar novamente.
- Limite de segurança: 72 alarmes por vez.
