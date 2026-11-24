package simbiotics.library.models.david;

import jp.ac.keio.bio.fun.libsbmlsim.libsbmlsimConstants;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.reporter.BasuReporter;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.schedules.pipette.PipetteEvent;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;
import simbiotics.utils.files.ParameterTemplateGenerator;

import java.awt.*;

/**
 * Created by jonny on 14/04/18.
 */
public class BasuModel extends Model {
    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(BasuModel.class);
        initialise(BasuModel.class);
    }

    public void prestep(){
        World world = World.getInstance();
        if(world.getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }


    /** Model parameters **/

    // world dimensions
    public static double world_x = 50;
    public static double world_y = 10;
    public static double world_z = 50;

    // is the world 3D or not (the Y dimension will ignored if 2D)
    public static boolean is3D = false;

    // the binary depth of the extracellular diffusion grid (how many times to split each axis in half)
    public static int grid_depth = 5;

    // radius of bacteria
    public static double radius = 0.5;

    // initial number of bacteira
    public static int initial_population = 10;

    // data collection period
    public static double sample_period = 0.01;

    // time at which the simulation ends
    public static double end_time = 500;

    // the diffusion and degradation rate of AHL
    public static double diffusion_rate = 0.1;
    public static double degradation_rate = 0;

    // permeation rate of AHL through the cell membrane (it is an 'active' transport mechanism, taking AHL into the cell at this rate)
    public static double permeation_rate = 50;

    // the period to call libsbmlsim, and its internal timestep to solve the sbml model
    public static double sbml_period = 0.25;
    public static double sbml_timestep = 0.001;

    public enum Experiment {
        WELL_MIXED, RADIAL, LINEAR, CELL_BY_CELL
    }
    public static Experiment experiment = Experiment.RADIAL;

    /** Build the model **/
    public void build(){

        /******************************/
        /** Creating the environment **/
        /******************************/

        if(experiment == Experiment.CELL_BY_CELL){
            world_x = 25;
            world_y = 1;
            world_z = 25;
            is3D = false;
            grid_depth = 4;
        }

        // create the cuboidal world
        defineWorldSize(world_x, world_y, world_z);

        // create the physics integrator (and whether it's constrained to 2D, which overrides the world dimension for the given axis (in this case it's the Y axis which is forced to 0))
        // the integrator users a Verlet-Stromer integration method (which is a Taylor expansion of Euler integration, this is done to reduce the integration error)
        if(is3D)
            definePhysics(new StandardPhysics());
        else
            definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0)));

        // create the collisions solver (this calculates the forces that colliding geometries act on each other, this force is then integrated by the physics integrator that we defined above)
        defineCollisions(new StandardCollisions());

        // create the diffusion solver, this calculates the movement of chemicals in the extracellular space, the parameter is an integer which specifies how many times to divide each axis into subvolumes
        // the integrator uses the Fick's law to solve the flux of chemicals between subvolumes
        defineDiffusion(new StandardDiffusion(grid_depth));



        /**************************************************/
        /** Creating the chemical and bacterial species  **/
        /**************************************************/

        // create the AHL chemical template, where the first parameter is the diffusion coefficient and the second is the degradation coefficient
        defineChemicalSpecies(new Chemical("AHL", diffusion_rate, degradation_rate));

        // create the spherical (coccus) geometry to represent the bacteria in 3D space
        defineMorphology(new CoccusMorphology(radius), "sphere");

        // create the bacterial behaviour module which contains the SBML model, to calculate the intracellular chemical reactions
        SBMLModule sbml = new SBMLModule("data/david/basu_simbiotics.xml", sbml_period, sbml_timestep);
        sbml.volume_conversion_factor = 1;
        sbml.solver = libsbmlsimConstants.MTHD_RUNGE_KUTTA_FEHLBERG_5;
        //sbml.solver = libsbmlsimConstants.MTHD_RUNGE_KUTTA;
        defineCellBehaviour(sbml, "sbml");

        // create the bacterial behaviour module describing the membrane, to calculate the movement (flux) of chemicals across the cells membrane
        Membrane membrane = new Membrane(false);
        membrane.membrane_fluxes.add(new MembraneFlux("AHL", permeation_rate, false, false));
        defineCellBehaviour(membrane, "membrane");

        // create the bacterial behaviour module describing the cells change in colour, based on the GFP protein amount
        defineCellBehaviour(new BasuReporter(), "reporter");

        // create our actual bacterial species, which has the spherical geometry, sbml, membrane and reporter behaviours
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, "sphere", "sbml", "membrane", "reporter"));



        /**************************************************/
        /** Creating the initial conditions and events   **/
        /**************************************************/

        int n = 0;
        switch(experiment){
            case WELL_MIXED:
                // create the initial population of bacterial
                defineInitialCondition(new InitialPopulation("cell", initial_population), "initial_population");

                // create the pipette events, where the first parameter is the chemical to pipette, the second is the position to pipette,
                // the third is the time to pipette at, the fourth is the amount of pipette, and the final is a boolean if the amount
                // describes a number of molecules, or a concentration. (false means it's a number of molecules)
                defineSchedule(new PipetteEvent("AHL", new double[]{-4.5, -4.5, -4.5}, 0, 5000.0, false), "my_pipette_event");
                defineSchedule(new PipetteEvent("AHL", new double[]{4.5, 4.5, 4.5}, 150, 10000.0, false), "my_pipette_event2");
                break;

            case LINEAR:
                // create the initial population of bacterial
                for(double x = -(world_x/2) + radius; x < (world_x/2) - radius; x += 4*radius){
                    for(double z = -(world_z/2) + radius; z < (world_z/2) - radius; z += 4*radius){
                        String cell_name = "cell_"+n;
                        defineCellAtPosition("cell", new double[]{x, 0, z}, cell_name);
                        n++;
                    }
                }

                // create the pipette events, where the first parameter is the chemical to pipette, the second is the position to pipette,
                // the third is the time to pipette at, the fourth is the amount of pipette, and the final is a boolean if the amount
                // describes a number of molecules, or a concentration. (false means it's a number of molecules)
                defineSchedule(new PipetteEvent("AHL", new double[]{-world_x/2, 0.0, 0.0}, 0, 5000.0, false), "my_pipette_event");
                defineSchedule(new PipetteEvent("AHL", new double[]{world_x/2, 0.0, 0.0}, 150, 10000.0, false), "my_pipette_event2");
                break;

            case RADIAL:
                // create the initial population of bacterial
                double offset = 1.5625;
                for(double x = -(world_x/2) + radius; x < (world_x/2) - radius; x += offset){
                    for(double z = -(world_z/2) + radius; z < (world_z/2) - radius; z += offset){
                        String cell_name = "cell_"+n;
                        defineCellAtPosition("cell", new double[]{x, 0, z}, cell_name);
                        n++;
                    }
                }

                // create the pipette events, where the first parameter is the chemical to pipette, the second is the position to pipette,
                // the third is the time to pipette at, the fourth is the amount of pipette, and the final is a boolean if the amount
                // describes a number of molecules, or a concentration. (false means it's a number of molecules)
                defineSchedule(new PipetteEvent("AHL", new double[]{0.0, 0.0, 0.0}, 0, 5000.0, false), "my_pipette_event");
                defineSchedule(new PipetteEvent("AHL", new double[]{0.0, 0.0, 0.0}, 150, 10000.0, false), "my_pipette_event2");
                break;

            case CELL_BY_CELL:
                double min_x = -(world_x/2) + (2*radius);
                offset = World.getInstance().getGridCellSize(Axis.X);
                defineCellAtPosition("cell", new double[]{min_x + (1 * offset) + offset/2, 0, offset/2}, "c1");
                defineCellAtPosition("cell", new double[]{min_x + (2 * offset) + offset/2, 0, offset/2}, "c2");
                defineCellAtPosition("cell", new double[]{min_x + (3 * offset) + offset/2, 0, offset/2}, "c3");
                defineCellAtPosition("cell", new double[]{min_x + (4 * offset) + offset/2, 0, offset/2}, "c4");
                defineCellAtPosition("cell", new double[]{min_x + (5 * offset) + offset/2, 0, offset/2}, "c5");
                defineCellAtPosition("cell", new double[]{min_x + (6 * offset) + offset/2, 0, offset/2}, "c6");
                defineCellAtPosition("cell", new double[]{min_x + (7 * offset) + offset/2, 0, offset/2}, "c7");
                defineCellAtPosition("cell", new double[]{min_x + (8 * offset) + offset/2, 0, offset/2}, "c8");
                defineCellAtPosition("cell", new double[]{min_x + (9 * offset) + offset/2, 0, offset/2}, "c9");
                defineCellAtPosition("cell", new double[]{min_x + (10 * offset) + offset/2, 0, offset/2}, "c10");

                defineSchedule(new PipetteEvent("AHL", new double[]{min_x, 0.0, 0.0}, 0, 5000.0, false), "my_pipette_event");
                defineSchedule(new PipetteEvent("AHL", new double[]{min_x, 0.0, 0.0}, 150, 10000.0, false), "my_pipette_event2");
                break;
        }


        /************************************/
        /** Creating the data collection   **/
        /************************************/

        // create the sampler, which periodically takes samples and writes them to file
        Sampler sampler = new Sampler(sample_period);
        sampler.addSample(new TotalChemicalQuantity("AHL"), "AHL");
        sampler.addSample(new TotalIntracellularChemicalQuantity("AHL"), "AHL_intra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("AHL"), "AHL_extra");
        sampler.addSample(new TotalChemicalQuantity("LacI"), "LacI");
        sampler.addSample(new TotalChemicalQuantity("LuxR"), "LuxR");
        sampler.addSample(new TotalChemicalQuantity("CI"), "CI");
        sampler.addSample(new TotalChemicalQuantity("GFP"), "GFP");
        sampler.addSample(new TotalChemicalQuantity("LacI_gfp"), "LacI_gfp");
        sampler.addSample(new WorldTime(), "world_time");
        defineExporter(sampler, "sample_data");

        if(experiment == Experiment.CELL_BY_CELL){
            Sampler sampler2 = new Sampler(sample_period);
            sampler2.addSample(new CellChemicalQuantity("GFP", "c1"), "c1_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c2"), "c2_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c3"), "c3_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c4"), "c4_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c5"), "c5_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c6"), "c6_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c7"), "c7_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c8"), "c8_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c9"), "c9_gfp");
            sampler2.addSample(new CellChemicalQuantity("GFP", "c10"), "c10_gfp");

            sampler2.addSample(new CellChemicalQuantity("AHL", "c1"), "c1_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c2"), "c2_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c3"), "c3_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c4"), "c4_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c5"), "c5_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c6"), "c6_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c7"), "c7_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c8"), "c8_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c9"), "c9_ahl");
            sampler2.addSample(new CellChemicalQuantity("AHL", "c10"), "c10_ahl");
            sampler2.addSample(new WorldTime(), "world_time");
            defineExporter(sampler2, "cell_data");
        }

        // flush the exporters to file periodically
        defineSchedule(new ExportPeriodically(1.0));
    }
}
