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

/*programma aggiornato 17/12/26
SOFTWARE
ottimizzazione: bulk caching, comandi inviati solo se cambiano, una sola lettura per ciclo
rampa flywheel e hook a tempo (rampa funzionante a ogni accensione)
protezioni sui tasti: tenere premuto per God Mode, tank e climbing
telemetria ridotta, aggiunti batteria e durata del ciclo
 */

package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import com.qualcomm.robotcore.util.ElapsedTime;

/*
 * ================================ COMANDI ================================
 *
 * CLAUDIO MODE (normale, due gamepad)
 *
 *   GAMEPAD 1 - GUIDA
 *     Stick sinistro (su/giù)     avanti / indietro
 *     Stick destro (dx/sx)        sterzo
 *     R2 / L2                     marcia su / giù
 *     X (tenere 0,5 s)            accende il climbing  (X di nuovo: spegne subito)
 *     Dpad su / giù               velocità climbing
 *     B (tenere 1 s)              guida tank on/off
 *
 *   GAMEPAD 2 - MECCANISMI
 *     Y                           flywheel on/off
 *     A (tenere)                  sparo (solo quando il flywheel è pronto)
 *     RB (tenere)                 intake
 *     LB (tenere)                 outtake (serve lo slider fuori)
 *     X                           slider fuori / dentro
 *     B                           servo aperto / chiuso
 *     Touchpad                    flywheel idle on/off
 *     R2 / L2                     hook su / giù
 *
 * GOD MODE (un gamepad fa tutto)
 *     Entrare/uscire: tenere 1 s  L3+R3 (gamepad 1)  oppure  L2+R2 (gamepad 2)
 *     Come sopra, ma: slider = Touchpad, idle = R3, niente hook e niente tank
 * =========================================================================
 */
@TeleOp(name = "FGC_Italy TeleOP", group = "TeleOp Competition")
public class TeleOpMovements_FGC_Italy extends LinearOpMode {

    // ---------------- FLYWHEEL (tick/secondo) ----------------
    private static final int TARGET_VELOCITY = 2000;
    private static final int IDLE_VELOCITY = 1200;
    private static final int SHOOT_MIN_VELOCITY = 1750;
    private static final int STOPPED_VELOCITY = 50;
    private static final double FLYWHEEL_RAMP = 1200;   // quanto sale la velocità in un secondo

    // ---------------- SERVO ----------------
    private static final double SERVO_CLOSE = 0.0;
    private static final double SERVO_OPEN = 0.25;
    private static final double SERVO_SHOOT = 0.25;
    private static final double SIN = 0.9;
    private static final double SOUT_LEFT = 0.40;
    private static final double SOUT_RIGHT = 0.42;
    private static final double SOUTTT = 0.0;
    private static final double HOOKUP = 0.48;
    private static final double HOOK_MIN = 0.25;
    private static final double HOOK_MAX = 0.92;
    private static final double HOOK_SPEED = 0.25;      // corsa del servo in un secondo

    // ---------------- GUIDA ----------------
    private static final int START_GEAR = 3;            // marce da 1 a 4

    // ---------------- PRESSIONI PROLUNGATE (secondi) ----------------
    private static final double HOLD_GOD_MODE = 1.0;
    private static final double HOLD_TANK = 1.0;
    private static final double HOLD_CLIMB = 0.5;

    // ---------------- HARDWARE ----------------
    private Motor leftMotor, rightMotor, intakeMotor, intakeSlowMotor, climbInt, climbEst;
    private Flywheel flywheelLeft, flywheelRight;
    private CachedServo servitoreRight, servitoreLeft, sliderRight, sliderLeft, hookServo;
    private VoltageSensor battery;

    // ---------------- STATO ----------------
    private boolean godMode = false;
    private boolean masterIsGamepad1 = true;
    private boolean tankMode = false;
    private int gear = START_GEAR;
    private boolean climbing = false;
    private int climbStep = 5;                          // da -9 a 9 (= potenza x10)
    private boolean servoOpen = false;
    private boolean sliderOut = false;
    private boolean fullSpeed = false;
    private boolean idleOn = false;
    private boolean velocityOk = false;
    private double flywheelCommand = 0;
    private double hookPos = HOOKUP;
    private boolean r3Was = false, r3Clean = false;

    // ---------------- TASTI ----------------
    private final Hold godHold1 = new Hold(), godHold2 = new Hold(), tankHold = new Hold(), climbHold = new Hold();
    private final Press climbPress = new Press(), gearUp = new Press(), gearDown = new Press();
    private final Press climbFaster = new Press(), climbSlower = new Press();
    private final Press servoPress = new Press(), sliderPress = new Press();
    private final Press fullPress = new Press(), idlePress = new Press();

    @Override
    public void runOpMode() throws InterruptedException {
        initHardware();

        telemetry.addLine("La vespa è in moto e pronta a partire.");
        telemetry.addLine("Premi PLAY per inserire la prima marcia");
        telemetry.update();

        waitForStart();

        ElapsedTime loopTimer = new ElapsedTime();
        ElapsedTime screenTimer = new ElapsedTime();
        ElapsedTime batteryTimer = new ElapsedTime();
        double volts = battery.getVoltage();
        double worstLoop = 0;

        while (opModeIsActive()) {
            double loop = loopTimer.seconds();
            loopTimer.reset();
            worstLoop = Math.max(worstLoop, loop);
            double dt = Math.min(loop, 0.1);    // evita scatti dopo un ciclo anomalo

            // una sola lettura per ciclo
            double velRight = flywheelRight.velocity();
            double velLeft = flywheelLeft.velocity();

            updateMode();

            Gamepad master = masterIsGamepad1 ? gamepad1 : gamepad2;
            Gamepad driver = godMode ? master : gamepad1;
            Gamepad operator = godMode ? master : gamepad2;

            drive(driver);
            climb(driver);
            mechanisms(operator, velRight, velLeft);
            flywheel(dt);
            if (!godMode) {
                moveHook(operator, dt);
            }
            hookServo.position(hookPos);

            if (batteryTimer.seconds() >= 1.0) {    // la batteria costa una lettura: 1 volta al secondo
                volts = battery.getVoltage();
                batteryTimer.reset();
            }
            if (screenTimer.seconds() >= 0.25) {
                showStatus(volts, worstLoop);
                screenTimer.reset();
                worstLoop = 0;
            }
        }
    }

    // =============================== LOGICA ===============================

    private void updateMode() {
        boolean combo1 = gamepad1.left_stick_button && gamepad1.right_stick_button;
        boolean combo2 = gamepad2.left_trigger > 0.5f && gamepad2.right_trigger > 0.5f;

        if (godHold1.update(combo1, HOLD_GOD_MODE)) {
            godMode = !godMode;
            if (godMode) masterIsGamepad1 = true;
        }
        if (godHold2.update(combo2, HOLD_GOD_MODE)) {
            godMode = !godMode;
            if (godMode) masterIsGamepad1 = false;
        }
    }

    private void drive(Gamepad pad) {
        boolean upHeld = pad.right_trigger > 0.5f;
        boolean downHeld = pad.left_trigger > 0.5f;
        boolean up = gearUp.update(upHeld);
        boolean down = gearDown.update(downHeld);
        if (!(upHeld && downHeld)) {             // entrambi = combo, non cambiare marcia
            if (up && gear < 4) gear++;
            if (down && gear > 1) gear--;
        }

        if (tankHold.update(!godMode && gamepad1.b, HOLD_TANK)) {
            tankMode = !tankMode;
        }

        double left, right;
        if (tankMode && !godMode) {
            left = -pad.left_stick_y;
            right = -pad.right_stick_y;
        } else {
            left = -pad.left_stick_y + pad.right_stick_x;
            right = -pad.left_stick_y - pad.right_stick_x;
            double max = Math.max(1.0, Math.max(Math.abs(left), Math.abs(right)));
            left /= max;
            right /= max;
        }

        double scale = gear * 0.25;
        leftMotor.power(left * scale);
        rightMotor.power(right * scale);
    }

    private void climb(Gamepad pad) {
        boolean pressed = climbPress.update(pad.x);
        boolean held = climbHold.update(pad.x, HOLD_CLIMB);

        if (climbing && pressed) {               // spegnere è immediato
            climbing = false;
            climbHold.consume();
        } else if (!climbing && held) {          // accendere richiede di tenere premuto
            climbing = true;
        }

        if (climbFaster.update(pad.dpad_up) && climbStep < 9) climbStep++;
        if (climbSlower.update(pad.dpad_down) && climbStep > -9) climbStep--;

        double power = climbing ? climbStep / 10.0 : 0;
        climbInt.power(power);
        climbEst.power(power);
    }

    private void mechanisms(Gamepad pad, double velRight, double velLeft) {
        if (servoPress.update(pad.b)) servoOpen = !servoOpen;
        if (fullPress.update(pad.y)) fullSpeed = !fullSpeed;
        if (sliderPress.update(godMode ? pad.touchpad : pad.x)) sliderOut = !sliderOut;
        if (idleToggled(pad)) idleOn = !idleOn;

        if (!fullSpeed) {
            velocityOk = false;
        } else if (velRight > SHOOT_MIN_VELOCITY && velLeft > SHOOT_MIN_VELOCITY) {
            velocityOk = true;
        }

        boolean shooting = pad.a && velocityOk;
        boolean intake = pad.right_bumper;
        boolean outtake = pad.left_bumper;
        boolean emptying = !shooting && !intake && outtake && sliderOut
                && velRight < STOPPED_VELOCITY && velLeft < STOPPED_VELOCITY;

        // SLIDER
        if (!sliderOut) {
            slider(SIN, SIN);
        } else if (emptying) {
            slider(SOUTTT, SOUTTT);
        } else if (!outtake) {
            slider(SOUT_LEFT, SOUT_RIGHT);
        }

        // INTAKE, SPARO, OUTTAKE
        double rest = servoOpen ? SERVO_OPEN : SERVO_CLOSE;
        if (shooting) {
            servitori(SERVO_SHOOT);
            intakePower(-0.8, -0.8);
        } else if (intake) {
            servitori(rest);
            intakePower(-1, -1);
        } else if (emptying) {
            servitori(rest);
            intakePower(1, 1);
        } else if (outtake && sliderOut) {
            intakePower(1, 0);
        } else {
            servitori(rest);
            intakePower(0, 0);
        }
    }

    /** Claudio Mode: touchpad. God Mode: R3 da solo (al rilascio, così non scatta con la combo L3+R3). */
    private boolean idleToggled(Gamepad pad) {
        if (!godMode) {
            r3Was = false;
            return idlePress.update(pad.touchpad);
        }
        boolean r3 = pad.right_stick_button;
        if (r3 && !r3Was) r3Clean = true;
        if (pad.left_stick_button) r3Clean = false;
        boolean toggled = !r3 && r3Was && r3Clean;
        r3Was = r3;
        return toggled;
    }

    private void flywheel(double dt) {
        if (fullSpeed) {
            flywheelCommand = Math.min(TARGET_VELOCITY, flywheelCommand + FLYWHEEL_RAMP * dt);
        } else {
            flywheelCommand = idleOn ? IDLE_VELOCITY : 0;
        }
        flywheelRight.command((int) flywheelCommand);
        flywheelLeft.command((int) flywheelCommand);
    }

    private void moveHook(Gamepad pad, double dt) {
        float up = pad.right_trigger;
        float down = pad.left_trigger;
        if (up > 0.5f && down > 0.5f) return;    // combo God Mode: hook fermo
        double move = up > 0.01f ? up : -down;
        hookPos = Math.max(HOOK_MIN, Math.min(HOOK_MAX, hookPos + move * HOOK_SPEED * dt));
    }

    private void slider(double left, double right) {
        sliderLeft.position(left);
        sliderRight.position(right);
    }

    private void servitori(double position) {
        servitoreRight.position(position);
        servitoreLeft.position(position);
    }

    private void intakePower(double fast, double slow) {
        intakeMotor.power(fast);
        intakeSlowMotor.power(slow);
    }

    private void showStatus(double volts, double worst) {
        String shot = !fullSpeed ? "spento (Y)" : velocityOk ? "PRONTO - tieni A" : "carica...";

        // righe che compaiono solo quando la funzione è attiva
        if (godMode) telemetry.addData("GOD MODE", "gamepad " + (masterIsGamepad1 ? 1 : 2));
        if (tankMode && !godMode) telemetry.addData("Guida", "TANK (tieni B)");
        if (climbing) telemetry.addData("CLIMBING", climbStep / 10.0);

        telemetry.addData("Marcia", gear);
        telemetry.addData("Sparo", shot);
        telemetry.addData("Slider", sliderOut ? "FUORI" : "DENTRO");
        telemetry.addData("Batteria / ciclo", "%.1f V / %.0f ms", volts, worst * 1000);
        telemetry.update();
    }

    // ============================== HARDWARE ==============================

    private void initHardware() {
        // Legge tutti gli encoder di un hub con una sola richiesta
        for (LynxModule hub : hardwareMap.getAll(LynxModule.class)) {
            hub.setBulkCachingMode(LynxModule.BulkCachingMode.AUTO);
        }
        battery = hardwareMap.voltageSensor.iterator().next();

        leftMotor = motor("left_motor", DcMotor.Direction.REVERSE, true, DcMotor.ZeroPowerBehavior.BRAKE);
        rightMotor = motor("right_motor", DcMotor.Direction.FORWARD, true, DcMotor.ZeroPowerBehavior.BRAKE);
        intakeMotor = motor("intake_motor", DcMotor.Direction.FORWARD, false, DcMotor.ZeroPowerBehavior.FLOAT);
        intakeSlowMotor = motor("second_intake_motor", DcMotor.Direction.REVERSE, false, DcMotor.ZeroPowerBehavior.FLOAT);
        climbInt = motor("climb_motor_int", DcMotor.Direction.REVERSE, true, DcMotor.ZeroPowerBehavior.BRAKE);
        climbEst = motor("climb_motor_est", DcMotor.Direction.REVERSE, true, DcMotor.ZeroPowerBehavior.BRAKE);

        flywheelRight = new Flywheel(configureFlywheel("flywheel_right"));
        flywheelLeft = new Flywheel(configureFlywheel("flywheel_left"));

        servitoreRight = servo("servitore_1", Servo.Direction.REVERSE);
        servitoreLeft = servo("servitore_2", Servo.Direction.FORWARD);
        sliderRight = servo("slider_dx", Servo.Direction.FORWARD);
        sliderLeft = servo("slider_sx", Servo.Direction.REVERSE);
        hookServo = servo("hook_servo", Servo.Direction.FORWARD);
    }

    private Motor motor(String name, DcMotor.Direction direction, boolean encoder,
                        DcMotor.ZeroPowerBehavior stop) {
        DcMotor m = hardwareMap.get(DcMotor.class, name);
        m.setDirection(direction);
        if (encoder) m.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        m.setMode(encoder ? DcMotor.RunMode.RUN_USING_ENCODER : DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        m.setZeroPowerBehavior(stop);
        return new Motor(m);
    }

    private DcMotorEx configureFlywheel(String name) {
        DcMotorEx m = hardwareMap.get(DcMotorEx.class, name);
        m.setDirection(DcMotorEx.Direction.REVERSE);
        m.setMode(DcMotorEx.RunMode.STOP_AND_RESET_ENCODER);
        m.setMode(DcMotorEx.RunMode.RUN_USING_ENCODER);
        m.setZeroPowerBehavior(DcMotorEx.ZeroPowerBehavior.FLOAT);
        return m;
    }

    private CachedServo servo(String name, Servo.Direction direction) {
        Servo s = hardwareMap.get(Servo.class, name);
        s.setDirection(direction);
        return new CachedServo(s);
    }

    // ========================= CLASSI DI SUPPORTO =========================
    // Motor, Flywheel e CachedServo mandano un comando all'hub solo se il valore è cambiato.

    private static final class Motor {
        private final DcMotor motor;
        private double last = Double.NaN;
        Motor(DcMotor motor) { this.motor = motor; }
        void power(double value) {
            if (value != last) {
                motor.setPower(value);
                last = value;
            }
        }
    }

    private static final class Flywheel {
        private final DcMotorEx motor;
        private int last = Integer.MIN_VALUE;
        Flywheel(DcMotorEx motor) { this.motor = motor; }
        double velocity() { return motor.getVelocity(); }
        void command(int value) {
            if (value != last) {
                motor.setVelocity(value);
                last = value;
            }
        }
    }

    private static final class CachedServo {
        private final Servo servo;
        private double last = Double.NaN;
        CachedServo(Servo servo) { this.servo = servo; }
        void position(double value) {
            if (value != last) {
                servo.setPosition(value);
                last = value;
            }
        }
    }

    /** true solo nell'istante in cui il tasto viene premuto. */
    private static final class Press {
        private boolean was;
        boolean update(boolean now) {
            boolean result = now && !was;
            was = now;
            return result;
        }
    }

    /** true una sola volta, dopo che il tasto è stato tenuto premuto per il tempo richiesto. */
    private static final class Hold {
        private final ElapsedTime timer = new ElapsedTime();
        private boolean down, done;
        boolean update(boolean pressed, double seconds) {
            if (!pressed) {
                down = false;
                done = false;
                return false;
            }
            if (!down) {
                down = true;
                timer.reset();
            }
            if (!done && timer.seconds() >= seconds) {
                done = true;
                return true;
            }
            return false;
        }
        void consume() {
            down = true;
            done = true;
        }
    }
}