package com.finquest.api.service;

/**
 * Curva de nível crescente (decisão de 06/12, substitui "cada nível = +100 XP").
 *
 * XP acumulado para chegar ao nível N = 50 × N × (N − 1)
 *   nível 1 → 0 · nível 2 → 100 · nível 3 → 300 · nível 4 → 600 · nível 5 → 1000 · nível 6 → 1500
 * Cada nível pede 100 XP a mais que o anterior (100, 200, 300, 400...).
 *
 * É a ÚNICA fonte da regra: o front deve ler xpMinimo / xpProximoNivel da API em vez de calcular.
 */
public final class CurvaNivel {

    private CurvaNivel() {}

    /** XP total necessário para estar no nível informado. */
    public static int xpParaNivel(int nivel) {
        if (nivel <= 1) return 0;
        return 50 * nivel * (nivel - 1);
    }

    /** Nível correspondente a um total de XP. */
    public static int nivelPorXp(int xp) {
        int nivel = 1;
        while (xp >= xpParaNivel(nivel + 1)) nivel++;
        return nivel;
    }
}
