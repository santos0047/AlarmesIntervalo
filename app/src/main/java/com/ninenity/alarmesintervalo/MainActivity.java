package com.ninenity.alarmesintervalo;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Cria alarmes no app de Relógio do sistema (Relógio da Xiaomi no Redmi 9)
 * entre um horário de início e um de término, com intervalos de 30 e/ou 20 minutos.
 *
 * Os alarmes são criados pelo intent padrão do Android AlarmClock.ACTION_SET_ALARM,
 * então eles aparecem e tocam pelo próprio Relógio da Xiaomi.
 */
public class MainActivity extends Activity {

    /** Pacote do Relógio da Xiaomi (MIUI) e do relógio padrão do Android. */
    private static final String PACOTE_RELOGIO_XIAOMI = "com.android.deskclock";

    /** Prefixo do rótulo: identifica os alarmes criados por este app. */
    private static final String PREFIXO_ROTULO = "Intervalo ";

    /** Tempo entre um intent e outro, para o Relógio não perder nenhum alarme. */
    private static final long ATRASO_ENTRE_ALARMES_MS = 800;

    /** Limite de segurança para não lotar o Relógio por engano. */
    private static final int MAX_ALARMES = 72;

    private static final String PREFS = "config";
    private static final String KEY_INICIO = "inicio";
    private static final String KEY_FIM = "fim";
    private static final String KEY_MODO = "modo";
    private static final String KEY_CRIADOS = "criados";

    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Button btnInicio, btnFim, btnCriar, btnCancelar, btnAbrirRelogio;
    private RadioGroup grupoIntervalo;
    private TextView txtPrevia, txtStatus;

    /** Horários em minutos desde 00:00. */
    private int inicioMin, fimMin;
    private boolean ocupado = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        btnInicio = findViewById(R.id.btnInicio);
        btnFim = findViewById(R.id.btnFim);
        btnCriar = findViewById(R.id.btnCriar);
        btnCancelar = findViewById(R.id.btnCancelar);
        btnAbrirRelogio = findViewById(R.id.btnAbrirRelogio);
        grupoIntervalo = findViewById(R.id.grupoIntervalo);
        txtPrevia = findViewById(R.id.txtPrevia);
        txtStatus = findViewById(R.id.txtStatus);

        inicioMin = prefs.getInt(KEY_INICIO, 8 * 60);
        fimMin = prefs.getInt(KEY_FIM, 12 * 60);
        int modoSalvo = prefs.getInt(KEY_MODO, 0);
        if (modoSalvo >= 0 && modoSalvo < grupoIntervalo.getChildCount()) {
            grupoIntervalo.check(grupoIntervalo.getChildAt(modoSalvo).getId());
        }

        btnInicio.setOnClickListener(v -> escolherHora(true));
        btnFim.setOnClickListener(v -> escolherHora(false));
        grupoIntervalo.setOnCheckedChangeListener((g, id) -> {
            prefs.edit().putInt(KEY_MODO, g.indexOfChild(findViewById(id))).apply();
            atualizarTela();
        });
        btnCriar.setOnClickListener(v -> confirmarCriacao());
        btnCancelar.setOnClickListener(v -> confirmarCancelamento());
        btnAbrirRelogio.setOnClickListener(v -> abrirRelogio());

        atualizarTela();
    }

    // ---------------------------------------------------------------- Horários

    private void escolherHora(boolean inicio) {
        int atual = inicio ? inicioMin : fimMin;
        new TimePickerDialog(this, (view, h, m) -> {
            if (inicio) {
                inicioMin = h * 60 + m;
                prefs.edit().putInt(KEY_INICIO, inicioMin).apply();
            } else {
                fimMin = h * 60 + m;
                prefs.edit().putInt(KEY_FIM, fimMin).apply();
            }
            atualizarTela();
        }, atual / 60, atual % 60, true).show();
    }

    /** Sequência de passos (em minutos) conforme a opção escolhida. */
    private int[] passos() {
        int id = grupoIntervalo.getCheckedRadioButtonId();
        if (id == R.id.rb30) return new int[]{30};
        if (id == R.id.rb20) return new int[]{20};
        if (id == R.id.rbAlt2030) return new int[]{20, 30};
        return new int[]{30, 20};
    }

    /**
     * Calcula todos os horários entre início e fim (inclusive).
     * Se o fim for menor que o início, considera que passa da meia-noite.
     */
    private List<Integer> calcularHorarios() {
        List<Integer> lista = new ArrayList<>();
        int fim = fimMin;
        if (fim == inicioMin) return lista;
        if (fim < inicioMin) fim += 24 * 60;

        int[] passos = passos();
        int t = inicioMin;
        int i = 0;
        while (t <= fim && lista.size() <= MAX_ALARMES) {
            lista.add(t % (24 * 60));
            t += passos[i % passos.length];
            i++;
        }
        return lista;
    }

    private static String fmt(int minutos) {
        return String.format(Locale.US, "%02d:%02d", minutos / 60, minutos % 60);
    }

    private void atualizarTela() {
        btnInicio.setText(fmt(inicioMin));
        btnFim.setText(fmt(fimMin));

        List<Integer> horarios = calcularHorarios();
        if (horarios.isEmpty()) {
            txtPrevia.setText("O horário de início e o de término são iguais.");
        } else if (horarios.size() > MAX_ALARMES) {
            txtPrevia.setText("Isso daria mais de " + MAX_ALARMES
                    + " alarmes. Diminua o período.");
        } else {
            StringBuilder sb = new StringBuilder();
            sb.append(horarios.size()).append(" alarmes:\n");
            for (int k = 0; k < horarios.size(); k++) {
                if (k > 0) sb.append(k % 6 == 0 ? "\n" : "  ·  ");
                sb.append(fmt(horarios.get(k)));
            }
            txtPrevia.setText(sb.toString());
        }

        List<String> criados = lerCriados();
        if (criados.isEmpty()) {
            txtStatus.setText("Nenhum alarme criado por este app no momento.");
        } else {
            txtStatus.setText("Alarmes criados por este app (" + criados.size() + "):\n"
                    + TextUtils.join("  ·  ", criados));
        }

        btnCriar.setEnabled(!ocupado);
        btnCancelar.setEnabled(!ocupado && !criados.isEmpty());
    }

    // ---------------------------------------------------------------- Criar

    private void confirmarCriacao() {
        List<Integer> horarios = calcularHorarios();
        if (horarios.isEmpty() || horarios.size() > MAX_ALARMES) {
            Toast.makeText(this, "Ajuste os horários primeiro.", Toast.LENGTH_SHORT).show();
            return;
        }
        String extra = lerCriados().isEmpty() ? ""
                : "\n\nOs alarmes criados antes por este app continuam no Relógio. "
                + "Cancele-os primeiro se não quiser duplicar.";
        new AlertDialog.Builder(this)
                .setTitle("Criar " + horarios.size() + " alarmes?")
                .setMessage("De " + fmt(inicioMin) + " até " + fmt(fimMin)
                        + ". Eles serão adicionados no Relógio da Xiaomi." + extra)
                .setPositiveButton("Criar", (d, w) -> criarAlarmes(horarios))
                .setNegativeButton("Voltar", null)
                .show();
    }

    private void criarAlarmes(List<Integer> horarios) {
        ocupado = true;
        atualizarTela();
        criarProximo(horarios, 0, 0);
    }

    /** Envia um alarme por vez, com um pequeno atraso entre eles. */
    private void criarProximo(List<Integer> horarios, int indice, int falhas) {
        if (indice >= horarios.size()) {
            ocupado = false;
            atualizarTela();
            String msg = (horarios.size() - falhas) + " alarmes enviados ao Relógio.";
            if (falhas > 0) msg += " " + falhas + " falharam.";
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            return;
        }

        int min = horarios.get(indice);
        String hora = fmt(min);

        Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, min / 60)
                .putExtra(AlarmClock.EXTRA_MINUTES, min % 60)
                .putExtra(AlarmClock.EXTRA_MESSAGE, PREFIXO_ROTULO + hora)
                .putExtra(AlarmClock.EXTRA_VIBRATE, true)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true); // cria sem abrir a tela do Relógio
        // Sem EXTRA_DAYS => alarme de uma vez só (não repete).
        direcionarParaRelogio(intent);

        int novasFalhas = falhas;
        try {
            startActivity(intent);
            adicionarCriado(hora);
        } catch (ActivityNotFoundException | SecurityException e) {
            novasFalhas++;
        }

        int finalFalhas = novasFalhas;
        handler.postDelayed(() -> criarProximo(horarios, indice + 1, finalFalhas),
                ATRASO_ENTRE_ALARMES_MS);
    }

    // ---------------------------------------------------------------- Cancelar

    private void confirmarCancelamento() {
        List<String> criados = lerCriados();
        if (criados.isEmpty()) return;
        new AlertDialog.Builder(this)
                .setTitle("Cancelar " + criados.size() + " alarmes?")
                .setMessage("O app vai pedir ao Relógio da Xiaomi para desligar os alarmes "
                        + "com o rótulo \"" + PREFIXO_ROTULO.trim() + "\". Seus outros alarmes "
                        + "não são afetados.")
                .setPositiveButton("Cancelar alarmes", (d, w) -> cancelarAlarmes(criados))
                .setNegativeButton("Voltar", null)
                .show();
    }

    private void cancelarAlarmes(List<String> criados) {
        ocupado = true;
        atualizarTela();
        cancelarProximo(criados, 0, 0);
    }

    private void cancelarProximo(List<String> criados, int indice, int falhas) {
        if (indice >= criados.size()) {
            salvarCriados(new ArrayList<>());
            ocupado = false;
            atualizarTela();
            mostrarResultadoCancelamento(falhas);
            return;
        }

        String hora = criados.get(indice);
        Intent intent = new Intent(AlarmClock.ACTION_DISMISS_ALARM)
                .putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE, AlarmClock.ALARM_SEARCH_MODE_LABEL)
                .putExtra(AlarmClock.EXTRA_MESSAGE, PREFIXO_ROTULO + hora)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        direcionarParaRelogio(intent);

        int novasFalhas = falhas;
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            novasFalhas++;
        }

        int finalFalhas = novasFalhas;
        handler.postDelayed(() -> cancelarProximo(criados, indice + 1, finalFalhas),
                ATRASO_ENTRE_ALARMES_MS);
    }

    private void mostrarResultadoCancelamento(int falhas) {
        String msg = falhas > 0
                ? "O Relógio deste celular não aceitou o cancelamento automático. "
                  + "Abra o Relógio e exclua os alarmes com o rótulo \"Intervalo\"."
                : "Pedido de cancelamento enviado. Confira no Relógio: se algum alarme "
                  + "\"Intervalo\" ainda estiver ativo, o MIUI ignorou o pedido e ele precisa "
                  + "ser excluído manualmente (segure o alarme > Excluir).";
        new AlertDialog.Builder(this)
                .setTitle("Cancelamento")
                .setMessage(msg)
                .setPositiveButton("Abrir Relógio", (d, w) -> abrirRelogio())
                .setNegativeButton("OK", null)
                .show();
    }

    // ---------------------------------------------------------------- Utilidades

    /** Usa o Relógio da Xiaomi se ele estiver instalado; senão, o relógio padrão. */
    private void direcionarParaRelogio(Intent intent) {
        intent.setPackage(PACOTE_RELOGIO_XIAOMI);
        if (intent.resolveActivity(getPackageManager()) == null) {
            intent.setPackage(null);
        }
    }

    private void abrirRelogio() {
        Intent intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        direcionarParaRelogio(intent);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(PACOTE_RELOGIO_XIAOMI);
            if (launch != null) startActivity(launch);
            else Toast.makeText(this, "Relógio não encontrado.", Toast.LENGTH_SHORT).show();
        }
    }

    private List<String> lerCriados() {
        String s = prefs.getString(KEY_CRIADOS, "");
        List<String> lista = new ArrayList<>();
        if (!s.isEmpty()) {
            for (String h : s.split(",")) if (!h.isEmpty()) lista.add(h);
        }
        return lista;
    }

    private void salvarCriados(List<String> lista) {
        prefs.edit().putString(KEY_CRIADOS, TextUtils.join(",", lista)).apply();
    }

    private void adicionarCriado(String hora) {
        List<String> lista = lerCriados();
        if (!lista.contains(hora)) lista.add(hora);
        salvarCriados(lista);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
