package simbiotics.library.models.other;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model0_Growth extends Model {
    public static void main(String[] args){
        initialise(Model0_Growth.class);

    }

    public static double sample_period = 1.0;
    public static double world_size = 1000;
    public static int initial_population = 1000;
    public static double growth_rate = 0.1;
    public static double growth_deviation = 0.5;

    public void build(){

        defineConstant("SPAWN_BOUNDARY_MARGIN", 1);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_size);

        // define the physics solver, force components, and the laws dictating geometry collisions
        definePhysics(new StandardPhysics(new Collisions(), new Brownian(2.0), new Friction(2)));
        defineCollisions(new StandardCollisions());

        // define the diffusion solver
        defineDiffusion(new StandardDiffusion(0));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new ConstantGrowth(growth_rate, growth_deviation), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // define a cellular morphology
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(216, 58, 58, 175), "sphere", "growth", "mitosis"));

        // define the initial cell populations
        defineInitialCondition(new InitialPopulation("species_a", initial_population), "initial_population_image");

        // define a povray exporter
        Sampler sampler = new Sampler(sample_period);
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new CellNumber("species_a"), "species_a");
        defineExporter(sampler, "sample_data");
        defineExporter(new GeometryImageExporter(sample_period), "geometry_image");
        defineSchedule(new ExportPeriodically(sample_period), "export_periodically");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
           /* try{
                ParameterTemplateGenerator.writeParameterTemplate(getClass());
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }*/
            //   this.saveToJSON("/home/jonny/project/biofilm/gui/1_aggregation.json");
        }
    }
}
