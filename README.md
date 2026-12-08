# OpenPrime — Calculadora Gráfica e Simbólica CAS para Android

Calculadora científica, gráfica 2D/3D e simbólica (CAS) inspirada na ergonomia de **51 teclas da HP Prime**, modernizada em Jetpack Compose (Kotlin) com tela *edge-to-edge*, tema escuro OLED/claro, gestos *Swipe-Up* para `Shift` e D-Pad Trackpad híbrido.

## Principais Recursos
- **Motor Simbólico CAS 100% Nativo em Kotlin (zero dependência pesada, 100% offline):**
  - Aritmética racional exata (`BigInteger`), números complexos (`a+bi`), simplificação canônica, `expand`, `factor` (inteiros e polinômios), `apart` (frações parciais).
  - Cálculo simbólico: derivadas `d/dx` / `diff` (1ª e n-ésima ordem), integrais simbólicas `int` (linearidade, u-substituição, integração por partes) e definidas (FTC + Simpson), `limit` (L'Hôpital), `series`/`taylor`, `sum` e `product`.
  - Solucionador de equações polinomiais (raízes reais e complexas via Durand-Kerner), transcendentes (`nsolve`), sistemas lineares (`solve({eq1, eq2}, {x, y})`) e EDOs lineares de 1ª e 2ª ordem (`dsolve`).
  - **Transformada de Laplace e Inversa** (`laplace` / `ilaplace`), incluindo polos complexos conjugados.
  - **Álgebra Linear completa:** `det`, `inv`, `transpose`, `rref`, `rank`, `trace`, `eigenvalues` (reais e complexos), `dot`, `cross` e `norm`.
- **Modo HOME + Pilha RPN clássica:** `SWAP`, `DUP`, `DROP`, `OVER`, `ROLL`, variáveis globais (`STO▸`).
- **Motor Gráfico 60fps:**
  - **Função 2D (`Symb`/`Plot`/`Num`):** Até 8 curvas, pinça/pan, modo Trace com `dy/dx`, raízes, extremos e sombreamento de integral.
  - **Gráficos 3D:** Superfícies `Z(X, Y)` interativas com projeção perspectiva, mapa de cores por altitude e rotação touch.
  - **Polar `R(θ)` e Paramétrico `(X(t), Y(t))`**.
- **Suite Integrada (tecla `Apps`):** Solucionador, Editor de Matrizes, Planilha (`=A1+B1`, `=SUM`, `=AVG`), Estatística + Regressão Linear, Finanças TVM e Engenharia (Diagrama de Bode `G(s)`, Conversor de Unidades e Constantes).

---

## Como subir no GitHub e baixar o APK compilado

1. Crie um repositório novo no GitHub (por exemplo: `OpenPrime`).
2. Descompacte o arquivo **`OpenPrime.zip`** em uma pasta no seu computador.
3. Envie **todos os arquivos e pastas** para a branch `main` (garanta que a pasta oculta `.github/workflows/build-apk.yml` esteja na raiz do repositório):
   ```bash
   git init
   git add .
   git commit -m "Initial commit - OpenPrime Android"
   git branch -M main
   git remote add origin https://github.com/SEU_USUARIO/OpenPrime.git
   git push -u origin main
   ```
4. No GitHub, acesse a aba **Actions** → clique no workflow **Build OpenPrime APK**.
5. Assim que o build ficar verde (~2 a 4 minutos), role até **Artifacts** e clique em **OpenPrime-APK** para baixar o `OpenPrime-debug.apk`.
6. Instale o APK no seu Android (habilite "Instalar apps desconhecidos" se solicitado).
