# Contexto comum das tasks — android-nucleo

## Ambiente (Windows, Git Bash)

```bash
export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk" ANDROID_SERIAL=emulator-5554
.venv/Scripts/python -m android.preparar            # da raiz do worktree; regrava android/gerado
cd android && ./gradlew connectedDebugAndroidTest --console=plain
```

`JAVA_HOME` já aponta para o JDK 17. `adb` está em `$ANDROID_HOME/platform-tools`. Um teste só:
`-Pandroid.testInstrumentationRunnerArguments.class=io.github.nuccig.hilohelper.MotorTest`.
Leia o exit code direto, sem pipe: redirecione a saída para um arquivo fora do repo e leia as linhas de erro.

## Emulador

`emulator-5554` é o AVD `hilo`, já ligado. Ele tem o jogo e o login do dono do projeto.
**Proibido:** reiniciar, apagar dados, desinstalar `com.trivela.madfut` ou `io.github.nuccig.hilo.spike`, abrir o jogo,
capturar a tela. Só instale e remova `io.github.nuccig.hilohelper` e o `.test` dele. O AVD `cuidado35` é de outro projeto.
Se o emulador não responder, devolva `BLOCKED`.

## Regras

- Kotlin espelha os nomes do Python, em português. Comentário só para o que o código não diz, no tom do repo.
- Sem dependência além de ONNX Runtime Android 1.32.0, OpenCV Android 5.1.0 e AndroidX Test (runner 1.7.0, ext:junit 1.3.0).
- Sem abstração que ninguém pediu. Libere os `Mat` nativos em laços grandes.
- Tolerância não cresce para passar o teste. Divergência se investiga pela etapa anterior no golden. Se só couber mais
  tolerância, diga no Report o valor medido e a causa.
- Golden errado ou faltando: corrija só se `android/preparar.py` for do seu escopo; senão, relate.
- Não rode git de escrita. Não mexa em `hol/`.

## OpenCV 5 no Android (conferido no AAR 5.1.0)

- `OpenCVLoader.initLocal()` carrega a biblioteca.
- `minAreaRect`, `boxPoints` e `getPerspectiveTransform` estão em `org.opencv.geometry.Geometry`, não em `Imgproc`.
- `matchTemplate`, `HoughCircles`, `Canny`, `findContours`, `fillPoly`, `warpPerspective`, `connectedComponentsWithStats`
  seguem em `Imgproc`; `reduce`, `inRange`, `mean`, `copyMakeBorder`, `minMaxLoc` em `Core`.
- Na dúvida, extraia o `classes.jar` do AAR do cache do Gradle e rode `javap -cp classes.jar org.opencv.imgproc.Imgproc`.
- Decodifique PNG com `Imgcodecs.imdecode(..., IMREAD_UNCHANGED)`. `BitmapFactory` pré-multiplica o alfa e muda a conta.

## Armadilhas do porte

- `round` do Python e `np.round` arredondam o meio para o par: `Math.rint`. `int()` trunca: `toInt()`.
- `cv2.resize` sem `interpolation` é bilinear.
- `np.argsort` padrão não é estável; `sort`/`sorted` do Python é.
- O RapidOCR passa por `preprocess_img` também só no reconhecimento: menor lado abaixo de 30 é ampliado e os lados viram
  múltiplos de 32.
- Um `Mat` do numpy fatiado (`rec[a:b, c:d]`) corta no limite da imagem; `Mat.submat` lança exceção.
- O alfabeto do reconhecimento está no metadado `character` do modelo: `splitlines()`, mais o espaço no fim e `blank` no
  índice 0.
- `\d` do Python casa dígitos de outros alfabetos, mas não `①`.
- O PC usa 6 threads no OCR (`threads_ocr`), limitadas pelos núcleos.

## Medido no PC (2026-12-25, base de 21.267 cartas)

As 3 rodadas da demo leem 12 a 13 caixas cada. Nos 39 recortes, a menor nota certa é 0,596 (`clube-91-1`) e o corte é 0,50.
Os 8 recortes de posição são lidos com `_so_reconhecer`.
