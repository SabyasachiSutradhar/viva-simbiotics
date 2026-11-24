package simbiotics.verification.collisions;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialCellPosition;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.ParameterTemplateGenerator;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class VER_TwoCellsColliding extends Model {
    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(VER_TwoCellsColliding.class);
        initialise(VER_TwoCellsColliding.class);
    }

    public static double world_size = 100;
    public static double brownian_constant = 1.0;
    public static double friction_constant = 0.0;
    public static double radius = 0.5;
    public static int initial_population = 1000;
    public static double sample_time = 0.01;
    public static double end_time = 100;
    public static double[] the_force = new double[]{10, 0, 0};

    public void build(){

        SimbioticsConfig.results_dir = "verification/results/VER_TwoCellsColliding/";
        SimbioticsConfig.parallel = true;

        defineConstant("TIME_STEP", 0.01);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_size);

        // define the physics solver, force components, and the laws dictating geometry collisions
        definePhysics(new StandardPhysics(new Collisions(), new Friction(friction_constant)));
        defineCollisions(new StandardCollisions());

        // define the diffusion solver
        defineDiffusion(new StandardDiffusion(0));

        // define a cellular morphology
        defineMorphology(new CoccusMorphology(radius), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere"));

        // define the initial cell populations
        defineInitialCondition(new InitialCellPosition("species_a", "c1", -5, 0.0, 0.0), "initial_cell1");
        defineInitialCondition(new InitialCellPosition("species_b", "c2", 5, 0.0, 0.0), "initial_cell2");

        // define data sampling
        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new MSD("msd", "c1"), "msd1");
        sampler.addSample(new MSD("msd", "c2"), "msd2");
        sampler.addSample(new VAC("vac", "c1"), "vac1");
        sampler.addSample(new VAC("vac", "c2"), "vac2");
        sampler.addSample(new TotalVelocity("c1"), "total_vel1");
        sampler.addSample(new TotalVelocity("c2"), "total_vel2");
        sampler.addSample(new TotalVelocity(), "total_vel");
        sampler.addSample(new AverageVelocity(), "avg_vel");
        sampler.addSample(new WorldTime(), "world_time");
        defineExporter(sampler, "data");
        defineSchedule(new ExportPeriodically(sample_time), "save_data");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            getCell("c1").getGeometry().applyForce(the_force);
           // getCell("c2").getGeometry().applyForce(Maths.negativeMatrix(the_force));
        }
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }
}
