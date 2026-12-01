package com.sheep_flock;

import java.io.InputStream;
import java.lang.reflect.Array;
import java.util.Random;

import com.sheep_flock.Instincts.Grazing;
import com.sheep_flock.ui.MyCanvas;

import javafx.application.Application;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import com.sheep_flock.MathUtils;

public class Main extends Application {

    protected Random rand;

    private int canvasWidth = 800;
    private int canvasHeight = 600;
    public static Entity[] allEntities;

    public static Entity[] getAllEntities() {
        return allEntities;
    }

    @Override
    public void start(Stage stage) {
        stage.setTitle("Sheep behaviour simulation");
        try (InputStream logo = Main.class.getResourceAsStream("/logo.png")) {
            if (logo == null) {
                throw new IllegalStateException("Window logo resource not found: /logo.png");
            }
            stage.getIcons().add(new Image(logo));
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Unable to load window logo: /logo.png", exception);
        }

        MyCanvas myCanvas = new MyCanvas(stage, canvasWidth, canvasHeight);
        Simulation simulation = new Simulation(myCanvas);
        //int i = 0;
        //int sheep_number = (int)(Math.random() * 16); // 0 to 15
        //allEntities = new Entity[sheep_number];
        //while (i < sheep_number) {
        //    Sheep dolly_n = new Sheep((float) (canvasWidth /( (Math.random() * 16) + 1)), canvasHeight / ( (int)(Math.random() * 16) + 2));
        //    simulation.addEntity(dolly_n);
        //    simulation.setDolly(dolly_n);
        //    //if (i == sheep_number - 1){
        //    //    System.out.println("stopping this sheep");
        //    //    dolly_n.test_stop();
        //    //}
        //    allEntities[i] = dolly_n;
        //    i += 1;
        //    dolly_n.currentBehaviour.getClass().getSimpleName();
        //}
        int sheepNumber = 5 + (int) (Math.random() * 13);
        Entity[] flock = new Entity[sheepNumber];
        for (int i = 0; i < sheepNumber; i++) {             // from 0, not 1
            float x = 50f + (float) (Math.random() * (canvasWidth  - 100));
            float y = 50f + (float) (Math.random() * (canvasHeight - 100));
            int angle = 3 + (int) (Math.random() * 180);
            int speed = 3 + (int) (Math.random() * 30);
            Sheep dolly = new Sheep(x, y);
            simulation.addEntity(dolly);
            simulation.setDolly(dolly);
            dolly.setSpeed(speed);
            //float desiredAngle = MathUtils.normalizeAngle(random);
            dolly.setAngle((float) Math.toRadians(angle));
            flock[i] = dolly;
        }
        Main.allEntities = flock;

        stage.setOnCloseRequest(event -> simulation.kill());
        simulation.run();
    }

    public static void main(String[] args) {
        launch(args);
    }

}
