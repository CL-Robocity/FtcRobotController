/*programma caricato e aggiornato 3/9/26 11:29
SOFTWARE
aggiunta controllo indipendente open servo,
aggiunta rotazione slowintake motor in intake,
aggiunta rotazione inversa flywheel in outtake,
modoifica utilizzo idle velocity (c'è ancora ma non serve)

HARDWARE
modifica altezza primo rullo intake
aggiunta due pezzi per blocco incastro palline sia buco sopra centrale che buchi laterali flywheel
prima prova slider
  */

/*programma caricato e aggiornato 4/9/26
SOFTWARE
aggiunta controllo unico prima dello sparo a 1700 giri
implementazione di tutte le funzioni sia su godmode che su claudiomode
modificate le velocità di outtake e flywheel a sparo
implementazione servo (slider_left,slider_right)
implementazione handle servo
implementazione posizioni SOUT 0.22 e SIN 0.00


PROGRAMMMA REFACTORIZZATO
La logica di meccanismi, climbing e guida era duplicata quasi identica tra Claudio Mode
e God Mode: due copie della stessa cosa che dovevano essere tenute manualmente allineate
(fonte di bug quando si modificava una copia e ci si dimenticava dell'altra).
Ora la logica vive in metodi unici (handleMechanisms, handleClimbing, driveArcade,
applyGearAndDrive), chiamati sia da Claudio Mode che da God Mode passando i tasti giusti
per ciascuna modalità. Il comportamento a runtime non cambia, cambia solo come è organizzato
il codice. Vedi i commenti nella sezione "METODI CONDIVISI" più sotto per i dettagli.

HARDWARE
aggiunta piccolo pezzo policarbonato sotto motore intakemotor per evitare incastro palline
spostamento a misura massima dei pezzi di appoggio al muro antibattuta per provare a contenere le palline sotto il canestro, poi li abbaimo spostati indietro
implementazione slider
  */

/*programma caricato e aggiornato 7/9/26
SOFTWARE
nulla

HARDWARE
alzato rulli e motori per evitare l'incastro delle palline in outtake
  */
/*
programma caricato e aggiornato 9/9/26

HARWARE
rivisitazione storica dell'intake con aggiunta di slider e altre boiate
  */
/*programma caricato e aggiornato 9/9/26
SOFTWARE
rese completamente parametriche per rimappatura controller tutte le funzioni handle..
tentativo con i suoni ma non funziona

HARDWARE
aggiustamento altezze di flywheel e intake, modifica rampa con discesa, creazione rete per sopra intake.


  */

/*programma caricato e aggiornato 12/9/26
SOFTWARE
handleSlider: controllo posizione slider tramite trigger analogici dell'operatore.
R2 incrementa la posizione verso SOUT, L2 la decrementa verso SIN.
Nessun trigger premuto = posizione bloccata all'ultimo valore.
Aggiunta telemetria posizione slider in tempo reale.

HARDWARE
finito ma non funzionante lo slider con intake
tentativo di sparo in retromarcia con vecchio drivetrain

programma caricato e aggiornato 13/9/26
SOFTWARE
aggiunta controllo sicurezza per flywheel con outtake etc
modificati sin e sout per nuove lunghezze servo e reso toggle rimuovendo funzione ausiliaria di ieri
inserite tutte le funzioni nel if (fullcontroller) cosi da avere due mappe diverse dei controlli in god e claudio mode

HARDWARE
aggiunta plexiglass frontale per parziale chiusura intake anche da aperto, manca la rete.
abbassato uno dei 4 pezzi della rampa per arrampicarsi meglio
rifatti gli zero di entrambi i servo

programma caricato e aggiornato 15/9/26
SOFTWARE
modifica combo, ora per l'operator sono i due trigger invece che i due stik

HARDWARE
riparazione ruota, rifatta altezza della rampa sotto, rifatta altezza della flywheel, modifica posizione ruota climbing per npn collidere con lo sparo


programma caricato e aggiornato 18/9/26
HARDWARE
modifica degli 0 dei servo e relative lunghezze cordini, test dei driver
taglio di un pezzo che per spostamento del climbing impediva la retrazione degli slider
prove varie per modificare l'attacco dei servo degli slider non andati a buon fine

programma caricato e aggiornato 19/9/26
SOFTWARE
modifica retrazione slider, ora di piu di prima
HARDWARE
diversi tagli agli alberi delle ruote motrici per farci stare il robot nella scatola di trasporto






  */

/* OTTIMIZZAZIONI 17/12/26:
 - Estrazione tutte costanti (magic numbers eliminati)
 - ButtonState class per edge detection pulito (sostituisce 12 variabili *StateBefore)
 - Cache hardware reads (getVelocity, getPosition, getCurrentPosition letti 1 volta/ciclo)
 - Servo write-only-on-change (soglia 0.001)
 - Telemetry throttling (update ogni 5 cicli = 10Hz invece di ogni ciclo)
 - Loop rate limiting fisso 50Hz (20ms)
 - Risolti conflitti mappatura God Mode (LEFT_BUMPER non più usato 2 volte)
 - Nuove mappature God Mode e Claudio Mode documentate e senza conflitti
 - Rimossi magic numbers da metodi condivisi, usano costanti
 - Variabili rinominate per coerenza (flywheelLeft/Right, camelCase)
*/

package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DigitalChannel;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.Telemetry;

@TeleOp(name = "FGC_Italy TeleOP", group = "TeleOp Competition")
public class TeleOpMovements_FGC_Italy extends LinearOpMode {

    // =========================================================================================
    // COSTANTI DI CONFIGURAZIONE (tutti i magic numbers estratti qui)
    // =========================================================================================
    // Flywheel
    private static final int TARGET_VELOCITY = 2000;
    private static final int IDLE_VELOCITY = 1200;
    private static final int VELOCITY_OK_THRESHOLD = 1750;
    private static final int FLYWHEEL_RAMP_MAX_STEP = 16;
    private static final int OUTTAKE_FLYWHEEL_MAX_VEL = 50;

    // Servo Posizioni
    private static final double SERVO_CLOSE = 0.0;
    private static final double SERVO_OPEN = 0.25;
    private static final double SERVO_SHOOT = 0.25;
    private static final double SLIDER_SIN = 0.9;      // Slider dentro (chiuso)
    private static final double SLIDER_SOUT = 0.35;    // Slider fuori (aperto)
    private static final double SLIDER_SOUT_FINE = 0.0; // Posizione extra per outtake
    private static final double SLIDER_SOUT_OFFSET_LEFT = 0.05;
    private static final double SLIDER_SOUT_OFFSET_RIGHT = 0.07;

    // Hook
    private static final double HOOK_UP = 0.48;
    private static final double HOOK_FLAG = 1.0;
    private static final double HOOK_MIN_POS = 0.25;
    private static final double HOOK_MAX_POS = 0.92;
    private static final double HOOK_INCREMENT = 0.005;

    // Drive
    private static final double SCALE_MIN = 0.25;
    private static final double SCALE_MAX = 1.0;
    private static final double SCALE_STEP = 0.25;
    private static final double CLIMB_VEL_MIN = -0.9;
    private static final double CLIMB_VEL_MAX = 0.9;
    private static final double CLIMB_VEL_STEP = 0.1;

    // Intake/Outtake powers
    private static final double INTAKE_POWER = -1.0;
    private static final double INTAKE_SLOW_POWER = -1.0;
    private static final double SHOOT_INTAKE_POWER = -0.8;
    private static final double SHOOT_SLOW_POWER = -0.8;
    private static final double OUTTAKE_POWER = 1.0;
    private static final double OUTTAKE_SLOW_POWER = 1.0;
    private static final double OUTTAKE_ALT_SLOW_POWER = 0.0;

    // Loop timing
    private static final long LOOP_PERIOD_MS = 20;      // 50 Hz target
    private static final int TELEMETRY_UPDATE_EVERY_N = 5; // Aggiorna telemetry ogni 5 cicli

    // Servo change threshold (evita scritture inutili)
    private static final double SERVO_POS_THRESHOLD = 0.001;

    // =========================================================================================
    // HARDWARE
    // =========================================================================================
    private DcMotor leftMotor, rightMotor, upIntakeMotor, upIntakeSlowMotor, climbMotorInt, climbMotorEst;
    private DcMotorEx flywheelLeft, flywheelRight;
    private Servo servitoreRight, servitoreLeft, sliderRight, sliderLeft, hookServo;
    private DigitalChannel magneticSensor;

    // =========================================================================================
    // STATO INTERNO
    // =========================================================================================
    // Flywheel ramp
    private int currentFlywheelPower = 0;

    // Button state trackers (sostituiscono tutte le *StateBefore variables)
    private final ButtonState servoToggleBtn = new ButtonState();
    private final ButtonState flywheelIdleBtn = new ButtonState();
    private final ButtonState flywheelFullSpeedBtn = new ButtonState();
    private final ButtonState usterModeBtn = new ButtonState();
    private final ButtonState combo1Btn = new ButtonState();
    private final ButtonState combo2Btn = new ButtonState();
    private final ButtonState climbingToggleBtn = new ButtonState();
    private final ButtonState climbingSpeedUpBtn = new ButtonState();
    private final ButtonState climbingSpeedDownBtn = new ButtonState();
    private final ButtonState sliderToggleBtn = new ButtonState();
    private final ButtonState hookToggleBtn = new ButtonState();
    private final ButtonState shiftUpBtnState = new ButtonState();
    private final ButtonState shiftDownBtnState = new ButtonState();

    // Stati logici
    private boolean servoToggleOpen = false;
    private boolean flywheelActivate = false;   // Idle mode
    private boolean flywheelFullSpeed = false;  // Full speed mode
    private boolean velocityOk = false;
    private boolean usterMode = false;
    private boolean fullController = false;     // God Mode
    private boolean masterIsGamepad1 = true;
    private boolean climbingMode = false;
    private boolean isSliderOpen = true;
    private boolean hookIsUp = false;

    // Valori variabili
    private double scale = 0.75;
    private double climbVelocity = 0.5;
    private double leftPower = 0;
    private double rightPower = 0;

    // Cache per hardware reads (aggiornati una volta per ciclo)
    private int cachedLeftEnc = 0;
    private int cachedRightEnc = 0;
    private double cachedFlywheelLeftVel = 0;
    private double cachedFlywheelRightVel = 0;
    private double cachedSliderPos = 0;
    private double cachedHookPos = 0;

    // Contatori per throttling
    private int loopCounter = 0;

    // =========================================================================================
    // HELPER CLASS: ButtonState per edge detection pulito e riutilizzabile
    // =========================================================================================
    private static class ButtonState {
        private boolean previous = false;

        /** Aggiorna lo stato e restituisce true se il tasto è appena stato premuto (rising edge) */
        public boolean update(boolean current) {
            boolean pressed = current && !previous;
            previous = current;
            return pressed;
        }

        /** Restituisce true se il tasto è appena stato rilasciato (falling edge) */
        public boolean released(boolean current) {
            boolean rel = !current && previous;
            previous = current;
            return rel;
        }

        /** Restituisce true se il tasto è tenuto premuto */
        public boolean held(boolean current) {
            previous = current;
            return current;
        }

        /** Reset dello stato (utile per cambio modalità) */
        public void reset() {
            previous = false;
        }

        /** Imposta lo stato precedente senza triggerare edge detection.
         * Utile quando si vuole "consumere" una pressione corrente (es. dopo un combo)
         * per evitare che il prossimo update() la veda come rising edge. */
        public void prime(boolean currentState) {
            previous = currentState;
        }
    }


    @Override
    public void runOpMode() throws InterruptedException {

        /// INITIALIZING SENSOR
        magneticSensor = hardwareMap.get(DigitalChannel.class, "magnetic_sensor");

        /// INITIALIZING MOTORS
        leftMotor = hardwareMap.get(DcMotor.class, "left_motor");
        rightMotor = hardwareMap.get(DcMotor.class, "right_motor");
        upIntakeMotor = hardwareMap.get(DcMotor.class, "intake_motor");
        upIntakeSlowMotor = hardwareMap.get(DcMotor.class, "second_intake_motor");

        servitoreRight = hardwareMap.get(Servo.class, "servitore_1");
        servitoreLeft = hardwareMap.get(Servo.class, "servitore_2");

        sliderRight = hardwareMap.get(Servo.class, "slider_dx");
        sliderLeft = hardwareMap.get(Servo.class, "slider_sx");

        flywheelRight = hardwareMap.get(DcMotorEx.class, "flywheel_right");
        flywheelLeft = hardwareMap.get(DcMotorEx.class, "flywheel_left");

        climbMotorInt = hardwareMap.get(DcMotor.class, "climb_motor_int");
        climbMotorEst = hardwareMap.get(DcMotor.class, "climb_motor_est");

        hookServo = hardwareMap.get(Servo.class, "hook_servo");

        /// SET MOVE DIRECTION OF MOTORS
        leftMotor.setDirection(DcMotor.Direction.REVERSE);
        rightMotor.setDirection(DcMotor.Direction.FORWARD);
        upIntakeMotor.setDirection(DcMotor.Direction.FORWARD); // è invertito (-1 intake, +1 outtake)
        upIntakeSlowMotor.setDirection(DcMotor.Direction.REVERSE);

        flywheelRight.setDirection(DcMotorEx.Direction.REVERSE);
        flywheelLeft.setDirection(DcMotorEx.Direction.REVERSE);

        servitoreRight.setDirection(Servo.Direction.REVERSE);
        servitoreLeft.setDirection(Servo.Direction.FORWARD);

        sliderLeft.setDirection(Servo.Direction.REVERSE);

        hookServo.setDirection(Servo.Direction.FORWARD);

        climbMotorInt.setDirection(DcMotor.Direction.REVERSE);
        climbMotorEst.setDirection(DcMotor.Direction.REVERSE);


        /// RESETTING THE ENCODER
        leftMotor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        rightMotor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);

        flywheelRight.setMode(DcMotorEx.RunMode.STOP_AND_RESET_ENCODER);
        flywheelLeft.setMode(DcMotorEx.RunMode.STOP_AND_RESET_ENCODER);

        climbMotorInt.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        climbMotorEst.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);


        /// SET TO USE THE ENCODER FOR THE SPEED
        leftMotor.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        rightMotor.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        upIntakeMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        upIntakeSlowMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        flywheelRight.setMode(DcMotorEx.RunMode.RUN_USING_ENCODER);
        flywheelLeft.setMode(DcMotorEx.RunMode.RUN_USING_ENCODER);

        climbMotorInt.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        climbMotorEst.setMode(DcMotor.RunMode.RUN_USING_ENCODER);


        /// SET THE MOTOR BEHAVIOR WHEN STOPPED
        leftMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        rightMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        upIntakeMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        upIntakeSlowMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);

        flywheelRight.setZeroPowerBehavior(DcMotorEx.ZeroPowerBehavior.FLOAT);
        flywheelLeft.setZeroPowerBehavior(DcMotorEx.ZeroPowerBehavior.FLOAT);

        climbMotorInt.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        climbMotorEst.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        //SENSORI
        magneticSensor.setMode(DigitalChannel.Mode.INPUT);


        /// WHEN THE ROBOT IS READY, PRESS PLAY
        telemetry.addLine("La vespa è in moto e pronta a partire.");
        telemetry.addLine("Premi PLAY per inserire la prima marcia");
        telemetry.update();


        waitForStart();

        // Loop timing
        ElapsedTime loopTimer = new ElapsedTime();

        while (opModeIsActive()) {
            loopTimer.reset();

            // =========================================================================================
            // CACHE HARDWARE READS (una sola volta per ciclo)
            // =========================================================================================
            cachedLeftEnc = leftMotor.getCurrentPosition();
            cachedRightEnc = rightMotor.getCurrentPosition();
            cachedFlywheelLeftVel = flywheelLeft.getVelocity();
            cachedFlywheelRightVel = flywheelRight.getVelocity();
            cachedSliderPos = sliderLeft.getPosition();
            cachedHookPos = hookServo.getPosition();

            // =========================================================================================
            // HOOK INIT (solo prima volta)
            // =========================================================================================
            if (!hookIsUp) {
                setHookPosition(HOOK_UP);
                hookIsUp = true;
            }

            // =========================================================================================
            // COMBO (L3+R3 su gamepad1 O trigger premuti su gamepad2) -> toggle God Mode
            // =========================================================================================
            boolean combo1Actual = gamepad1.right_stick_button && gamepad1.left_stick_button;
            boolean combo2Actual = gamepad2.right_trigger > 0.5 && gamepad2.left_trigger > 0.5;

            boolean combo1Pressed = combo1Btn.update(combo1Actual);
            boolean combo2Pressed = combo2Btn.update(combo2Actual);

            if (combo1Pressed) {
                fullController = !fullController;
                if (fullController) masterIsGamepad1 = true;
                resetButtonStatesForModeChange();
                // "Prima" i pulsanti L3/R3 per evitare che triggerino le funzioni individuali nello stesso ciclo
                // (altrimenti premendo L3+R3 per cambiare modalità si attiverebbero anche Idle/Slider)
                flywheelIdleBtn.prime(gamepad1.right_stick_button);
                sliderToggleBtn.prime(gamepad1.left_stick_button);
            }
            if (combo2Pressed) {
                fullController = !fullController;
                if (fullController) masterIsGamepad1 = false;
                resetButtonStatesForModeChange();
                // Per gamepad2 il combo usa i trigger, non L3/R3, quindi non serve prime
            }

            // =========================================================================================
            // ACTIVE GAMEPAD SELECTION
            // =========================================================================================
            Gamepad master = masterIsGamepad1 ? gamepad1 : gamepad2;
            Gamepad driver = fullController ? master : gamepad1;
            Gamepad operator = fullController ? master : gamepad2;

            // =========================================================================================
            // GUIDA
            // =========================================================================================
            // Uster Mode (tank drive) SOLO in Claudio Mode, tasto B su gamepad1
            if (!fullController) {
                if (usterModeBtn.update(gamepad1.b)) {
                    usterMode = !usterMode;
                }
            }

            if (!fullController && usterMode) {
                leftPower = -driver.left_stick_y;
                rightPower = -driver.right_stick_y;
            } else {
                driveArcade(-driver.left_stick_y, driver.right_stick_x);
            }

            // =========================================================================================
            // MARCE (trigger analogici > 0.5) - uguale in entrambe modalità
            // =========================================================================================
            applyGearAndDrive(driver.right_trigger > 0.5, driver.left_trigger > 0.5);

            // =========================================================================================
            // CLIMBING - stesso tasto X in entrambe modalità (su driver gamepad)
            // =========================================================================================
            handleClimbing(driver.x, driver.dpad_up, driver.dpad_down);

            // =========================================================================================
            // MECCANISMI E SLIDER - mappature diverse per modalità
            // =========================================================================================
            if (fullController) {
                // ----- GOD MODE (single gamepad master) -----
                // Mappatura NUOVA senza conflitti:
                // A = Sparo
                // B = Servo Toggle
                // X = Climbing Toggle (già gestito sopra su driver)
                // Y = Flywheel Full Speed Toggle
                // DPAD_UP/DOWN = Climbing Velocity (già gestito sopra)
                // RIGHT_BUMPER = Intake
                // LEFT_BUMPER = Outtake
                // RIGHT_STICK_BUTTON (R3) = Flywheel Idle Toggle
                // LEFT_STICK_BUTTON (L3) = Slider Toggle
                // TOUCHPAD = Hook Toggle
                handleMechanisms(
                        operator.a,                    // sparo
                        operator.b,                    // toggle servo
                        operator.right_stick_button,   // toggle Idle (R3)
                        operator.y,                    // toggle Full Speed
                        operator.right_bumper,         // intake
                        operator.left_bumper           // outtake
                );

                handleSlider(operator.left_stick_button, operator.left_bumper); // L3 = slider toggle, LB = outtake interlock

                handleHook(operator.touchpad);            // Touchpad = hook toggle
            } else {
                // ----- CLAUDIO MODE (dual gamepad) -----
                // DRIVER (gamepad1): Guida + Climbing + Marche
                // OPERATOR (gamepad2): Meccanismi + Slider + Hook
                // Mappatura operator:
                // A = Sparo
                // B = Servo Toggle
                // X = Slider Toggle
                // Y = Flywheel Full Speed Toggle
                // RIGHT_STICK_BUTTON (R3) = Flywheel Idle Toggle
                // RIGHT_BUMPER = Intake
                // LEFT_BUMPER = Outtake
                // RIGHT_TRIGGER / LEFT_TRIGGER = Hook analogico fine control
                handleMechanisms(
                        operator.a,                    // sparo
                        operator.b,                    // toggle servo
                        operator.right_stick_button,   // toggle Idle (R3)
                        operator.y,                    // toggle Full Speed
                        operator.right_bumper,         // intake
                        operator.left_bumper           // outtake
                );

                handleSlider(operator.x, operator.left_bumper);               // X = slider toggle, LB = outtake interlock

                handleFlag(operator.right_trigger, operator.left_trigger); // Hook analogico
            }

            // =========================================================================================
            // TELEMETRY THROTTLED (ogni TELEMETRY_UPDATE_EVERY_N cicli)
            // =========================================================================================
            loopCounter++;
            if (loopCounter >= TELEMETRY_UPDATE_EVERY_N) {
                loopCounter = 0;
                updateTelemetry();
            }

            // =========================================================================================
            // LOOP RATE LIMITING (target 50Hz = 20ms)
            // =========================================================================================
            long elapsed = (long) loopTimer.milliseconds();
            if (elapsed < LOOP_PERIOD_MS) {
                Thread.sleep(LOOP_PERIOD_MS - elapsed);
            }
        }
    }

    // =========================================================================================
    // METODI DI SUPPORTO PRIVATI
    // =========================================================================================

    /** Reset di tutti i ButtonState quando si cambia modalità (evita edge detection spurii) */
    private void resetButtonStatesForModeChange() {
        servoToggleBtn.reset();
        flywheelIdleBtn.reset();
        flywheelFullSpeedBtn.reset();
        usterModeBtn.reset();
        climbingToggleBtn.reset();
        climbingSpeedUpBtn.reset();
        climbingSpeedDownBtn.reset();
        sliderToggleBtn.reset();
        hookToggleBtn.reset();
        shiftUpBtnState.reset();
        shiftDownBtnState.reset();
    }

    /** Scrive su servo solo se la posizione è cambiata oltre la soglia */
    private void setServoPosition(Servo servo, double position) {
        if (Math.abs(servo.getPosition() - position) > SERVO_POS_THRESHOLD) {
            servo.setPosition(position);
        }
    }

    /** Scrive su entrambi i servo intake solo se cambiati */
    private void setIntakeServos(double position) {
        setServoPosition(servitoreRight, position);
        setServoPosition(servitoreLeft, position);
    }

    /** Scrive su entrambi gli slider solo se cambiati */
    private void setSliderPositions(double leftPos, double rightPos) {
        setServoPosition(sliderLeft, leftPos);
        setServoPosition(sliderRight, rightPos);
    }

    /** Scrive hook servo solo se cambiato */
    private void setHookPosition(double position) {
        setServoPosition(hookServo, position);
    }

    /** Aggiorna telemetry con valori cached (performance) */
    private void updateTelemetry() {
        telemetry.addData("Status", "Running");
        telemetry.addData("Left POWER", leftPower);
        telemetry.addData("Right POWER", rightPower);
        telemetry.addData("Left ENCODER", cachedLeftEnc);
        telemetry.addData("Right ENCODER", cachedRightEnc);
        telemetry.addData("Intake Power", upIntakeMotor.getPower());
        telemetry.addData("Right Flywheel velocity", cachedFlywheelRightVel);
        telemetry.addData("Left Flywheel velocity", cachedFlywheelLeftVel);
        telemetry.addData("Flywheel Idle", flywheelActivate ? "ON" : "OFF");
        telemetry.addData("Flywheel Full Speed", flywheelFullSpeed ? "ON" : "OFF");
        telemetry.addData("Velocity OK (sparo abilitato)", velocityOk ? "YES" : "NO");
        telemetry.addData("Servo toggle state", servoToggleOpen ? "OPEN" : "CLOSE");
        telemetry.addData("Uster Mode:", usterMode ? "Activated" : "Press B (solo Claudio Mode)");
        telemetry.addData("Full Control (God Mode)",
                fullController ? ("ADMIN - Master: GP" + (masterIsGamepad1 ? "1" : "2")) : "CLAUDIO MODE");
        telemetry.addData("Speed",
                (scale == 1.0) ? 4 : (scale == 0.75) ? 3 : (scale == 0.5) ? 2 : (scale == 0.25) ? 1 : "Folle");
        telemetry.addData("Climbing mode", climbingMode ? "Activated" : "OFF");
        telemetry.addData("Climbing velocity", climbVelocity);
        telemetry.addData("Slider open", isSliderOpen);
        telemetry.addData("Slider pos", cachedSliderPos);
        telemetry.addData("Hook pos", cachedHookPos);
        telemetry.update();
    }

    // =========================================================================================
    //                                    METODI CONDIVISI
    // =========================================================================================
    // Questi metodi contengono la logica che prima era scritta due volte (una per Claudio Mode
    // e una per God Mode). Ora vengono chiamati da entrambe le modalità nel loop principale,
    // passando come parametri i valori dei tasti letti dal gamepad giusto per quella modalità.
    // Se in futuro serve cambiare il comportamento di un meccanismo, basta modificarlo QUI:
    // la modifica si applica automaticamente sia a Claudio Mode che a God Mode.

    /**
     * Calcola leftPower/rightPower per la guida Arcade (throttle + sterzo), con normalizzazione
     * se la somma supera 1.0. Scrive direttamente nei campi leftPower/rightPower.
     *
     * @param throttle avanti/indietro, già con il segno giusto (tipicamente -stick_y)
     * @param spin     sterzo, tipicamente right_stick_x
     */
    private void driveArcade(double throttle, double spin) {
        leftPower = throttle + spin;
        rightPower = throttle - spin;

        double max = Math.max(Math.abs(leftPower), Math.abs(rightPower));
        if (max > 1.0) {
            leftPower /= max;
            rightPower /= max;
        }
    }

    /**
     * Gestisce il cambio marcia (scale) tramite i controlli passati, applica la scala
     * a leftPower/rightPower e li invia ai motori di trazione.
     *
     * @param shiftUpBtn   Tasto o condizione grilletto per aumentare la marcia (es. driver.right_trigger > 0.5)
     * @param shiftDownBtn Tasto o condizione grilletto per diminuire la marcia (es. driver.left_trigger > 0.5)
     */
    private void applyGearAndDrive(boolean shiftUpBtn, boolean shiftDownBtn) {
        if (shiftUpBtn && shiftUpBtnState.update(shiftUpBtn)) {
            if (scale < SCALE_MAX) scale += SCALE_STEP;
        }
        if (shiftDownBtn && shiftDownBtnState.update(shiftDownBtn)) {
            if (scale > SCALE_MIN) scale -= SCALE_STEP;
        }

        leftPower *= scale;
        rightPower *= scale;

        leftMotor.setPower(leftPower);
        rightMotor.setPower(rightPower);
    }

    /**
     * Gestisce il toggle del Climbing Mode e la regolazione della velocità di climbing.
     *
     * @param toggleClimbBtn Tasto associato all'attivazione del climbing (es. driver.x)
     * @param speedUpBtn     Tasto per aumentare la velocità di climbing (es. driver.dpad_up)
     * @param speedDownBtn   Tasto per diminuire la velocità di climbing (es. driver.dpad_down)
     */
    private void handleClimbing(boolean toggleClimbBtn, boolean speedUpBtn, boolean speedDownBtn) {
        if (climbingToggleBtn.update(toggleClimbBtn)) {
            climbingMode = !climbingMode;
        }

        if (climbingMode) {
            climbMotorInt.setPower(climbVelocity);
            climbMotorEst.setPower(climbVelocity);
        } else {
            climbMotorInt.setPower(0);
            climbMotorEst.setPower(0);
        }

        if (climbingSpeedUpBtn.update(speedUpBtn) && climbVelocity < CLIMB_VEL_MAX) {
            climbVelocity += CLIMB_VEL_STEP;
        }
        if (climbingSpeedDownBtn.update(speedDownBtn) && climbVelocity > CLIMB_VEL_MIN) {
            climbVelocity -= CLIMB_VEL_STEP;
        }
    }

    /**
     * Gestisce lo slider (toggle aperto/chiuso).
     * In God Mode: L3 (left_stick_button)
     * In Claudio Mode: X su gamepad2
     * Interlock: se outtake è attivo, NON muove lo slider (lo gestisce handleMechanisms)
     */
    private void handleSlider(boolean sliderToggleBtn, boolean outtakeBtn) {
        if (this.sliderToggleBtn.update(sliderToggleBtn)) {
            isSliderOpen = !isSliderOpen;
        }

        if (isSliderOpen) {
            setSliderPositions(SLIDER_SIN, SLIDER_SIN);
        } else if (!outtakeBtn) {
            // Posizione "fuori" con piccoli offset per allineamento meccanico
            // Solo se outtake NON è premuto (altrimenti handleMechanisms lo porta a SLIDER_SOUT_FINE)
            setSliderPositions(SLIDER_SOUT + SLIDER_SOUT_OFFSET_LEFT, SLIDER_SOUT + SLIDER_SOUT_OFFSET_RIGHT);
        }
        // Se outtakeBtn == true e slider chiuso: non fare nulla, handleMechanisms imposterà SLIDER_SOUT_FINE
    }

    /**
     * Gestisce l'hook (toggle su/giù via touchpad in God Mode).
     */
    private void handleHook(boolean hookBtn) {
        if (hookToggleBtn.update(hookBtn)) {
            hookIsUp = !hookIsUp;
            setHookPosition(hookIsUp ? HOOK_FLAG : HOOK_UP);
        }
    }

    /**
     * Gestisce TUTTI i meccanismi: toggle servo, sparo, intake/outtake, e i due stati del
     * flywheel (Idle e Full Speed). I tasti non vengono letti direttamente da un Gamepad qui
     * dentro: vengono passati già come booleani dal chiamante, perché Claudio Mode e God Mode
     * usano tasti leggermente diversi per Idle/Full Speed (per evitare conflitti con altri
     * comandi sullo stesso gamepad in God Mode). Così la LOGICA resta unica, mentre il MAPPING
     * dei tasti resta libero di variare tra le due modalità.
     * Priorità di stato del flywheel (dall'alto in basso):
     *   1) Full Speed attivo  -> rampa fino a TARGET_VELOCITY (2000)
     *   2) Idle attivo        -> velocità fissa IDLE_VELOCITY (1200), senza rampa
     *   3) nessuno dei due     -> velocità 0 (a meno che si stia tenendo premuto outtakeBtn,
     *                             che spinge il flywheel all'indietro per liberare palline incastrate)
     * Lo sparo (shootBtn) è abilitato solo se velocityOk è vera, cioè se il Full Speed è
     * attivo e ENTRAMBI i flywheel hanno superato VELOCITY_OK_THRESHOLD RPM. Una volta vera,
     * velocityOk resta vera finché il Full Speed non viene disattivato (si azzera subito).
     *
     * @param shootBtn        tasto sparo (A)
     * @param servoToggleBtn  tasto toggle servo (B)
     * @param idleToggleBtn   tasto toggle Idle (R3 in entrambe le modalità)
     * @param fullSpeedToggleBtn tasto toggle Full Speed (Y in entrambe le modalità)
     * @param intakeBtn       tasto intake (right bumper)
     * @param outtakeBtn      tasto outtake (left bumper)
     */
    private void handleMechanisms(boolean shootBtn, boolean servoToggleBtn, boolean idleToggleBtn,
                                  boolean fullSpeedToggleBtn, boolean intakeBtn, boolean outtakeBtn) {

        // --- Toggle servo (aperto/chiuso quando non si sta sparando o facendo intake/outtake) ---
        if (this.servoToggleBtn.update(servoToggleBtn)) {
            servoToggleOpen = !servoToggleOpen;
        }

        // --- Controllo velocityOk: si azzera appena si spegne il Full Speed, diventa vera
        //     quando entrambi i flywheel superano VELOCITY_OK_THRESHOLD con Full Speed attivo ---
        if (!flywheelFullSpeed) {
            velocityOk = false;
        }
        if (cachedFlywheelRightVel > VELOCITY_OK_THRESHOLD
                && cachedFlywheelLeftVel > VELOCITY_OK_THRESHOLD
                && flywheelFullSpeed) {
            velocityOk = true;
        }

        // --- Sparo / Intake / Outtake / stato di riposo ---
        double targetServoPos = servoToggleOpen ? SERVO_OPEN : SERVO_CLOSE;

        if (shootBtn && velocityOk) {
            // SPARO: servo in posizione shoot, intake spinge palline in flywheel
            setIntakeServos(SERVO_SHOOT);
            upIntakeMotor.setPower(SHOOT_INTAKE_POWER);
            upIntakeSlowMotor.setPower(SHOOT_SLOW_POWER);
        } else if (intakeBtn) {
            // INTAKE: servo segue toggle, motori aspirano
            setIntakeServos(targetServoPos);
            upIntakeMotor.setPower(INTAKE_POWER);
            upIntakeSlowMotor.setPower(INTAKE_SLOW_POWER);
        } else if (outtakeBtn && cachedFlywheelRightVel < OUTTAKE_FLYWHEEL_MAX_VEL
                && cachedFlywheelLeftVel < OUTTAKE_FLYWHEEL_MAX_VEL && !isSliderOpen) {
            // OUTTAKE completo: flywheel fermo, slider chiuso, motori spingono fuori
            setIntakeServos(targetServoPos);
            upIntakeMotor.setPower(OUTTAKE_POWER);
            upIntakeSlowMotor.setPower(OUTTAKE_SLOW_POWER);
            setSliderPositions(SLIDER_SOUT_FINE, SLIDER_SOUT_FINE);
        } else if (outtakeBtn && !isSliderOpen) {
            // OUTTAKE alternativo: solo intake motor, slow motor spento
            upIntakeMotor.setPower(OUTTAKE_POWER);
            upIntakeSlowMotor.setPower(OUTTAKE_ALT_SLOW_POWER);
        } else {
            // RIPOSO: servo segue toggle, motori spenti
            setIntakeServos(targetServoPos);
            upIntakeMotor.setPower(0);
            upIntakeSlowMotor.setPower(0);
        }

        // --- Toggle Idle ---
        if (flywheelIdleBtn.update(idleToggleBtn)) {
            flywheelActivate = !flywheelActivate;
        }

        // --- Toggle Full Speed ---
        if (flywheelFullSpeedBtn.update(fullSpeedToggleBtn)) {
            flywheelFullSpeed = !flywheelFullSpeed;
        }

        // --- Applica lo stato scelto al flywheel (priorità: Full Speed > Idle > spento) ---
        if (flywheelFullSpeed) {
            int filteredFullVelocity = updateFlywheelRamp(TARGET_VELOCITY);
            flywheelRight.setVelocity(filteredFullVelocity);
            flywheelLeft.setVelocity(filteredFullVelocity);
        } else if (flywheelActivate) {
            flywheelRight.setVelocity(IDLE_VELOCITY);
            flywheelLeft.setVelocity(IDLE_VELOCITY);
        } else if (!outtakeBtn) {
            // non azzerare se si sta tenendo premuto outtake (gestito sopra con slider)
            flywheelRight.setVelocity(0);
            flywheelLeft.setVelocity(0);
        }
    }

    /**
     * Controllo hook analogico per Claudio Mode (trigger destro/sinistro).
     * Muove il servo hook in modo proporzionale alla pressione del trigger.
     */
    private void handleFlag(double rightTrigger, double leftTrigger) {
        double currentPos = cachedHookPos; // usa cached value
        double newPos;

        if (rightTrigger > 0.01) {
            newPos = currentPos + rightTrigger * HOOK_INCREMENT;
        } else if (leftTrigger > 0.01) {
            newPos = currentPos - leftTrigger * HOOK_INCREMENT;
        } else {
            return; // nessun trigger premuto, non fare nulla
        }

        newPos = Math.max(HOOK_MIN_POS, Math.min(HOOK_MAX_POS, newPos));
        setHookPosition(newPos);
    }

    /**
     * Rampa la potenza del flywheel verso targetPower di al massimo FLYWHEEL_RAMP_MAX_STEP unità per ciclo,
     * per evitare sbalzi di corrente troppo bruschi quando si passa da fermo a Full Speed.
     */
    private int updateFlywheelRamp(int targetPower) {
        int error = targetPower - currentFlywheelPower;
        if (error > FLYWHEEL_RAMP_MAX_STEP) {
            currentFlywheelPower += FLYWHEEL_RAMP_MAX_STEP;
        } else if (error < -FLYWHEEL_RAMP_MAX_STEP) {
            currentFlywheelPower -= FLYWHEEL_RAMP_MAX_STEP;
        } else {
            currentFlywheelPower = targetPower;
        }
        return currentFlywheelPower;
    }
}