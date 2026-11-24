package simbiotics.library.models.igem;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.reporter.Reporter;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.devices.chemicals.grid_samples.GridExtracellularConc;
import simbiotics.library.devices.chemicals.grid_samples.GridIntracellularConc;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.schedules.pipette.PipetteEvent;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class iGEM_FullSmall extends Model {

    public static void main(String[] args) throws IllegalAccessException{
        initialise(iGEM_FullSmall.class);
    }

    public enum Distribution {
        MIXED, STRIPES, ROWS
    }

    //////////////////////////////////////////////////////////
    //////////            Parameters                //////////
    //////////////////////////////////////////////////////////

    // camera parameters
    public static boolean record = false;
    public static int frame_interval = 10;
    public static int frames_per_second = 3;
    public static double sample_period = 0.1;

    // data collection
    public static boolean export = true;
    public static String results_directory = "results/iGEM/test1/";

    // world set up
    public static boolean _3D = false;
    public static double world_x = 25;
    public static double world_y = 25;
    public static double world_z = 25;

    // diffusion grid resolution
    public static int grid_depth = 3;

    // physical forces
    public static double brownian_constant = 0.0;
    public static double friction_constant = 2.0;

    // chemical properties
    public static double iptg_diffusion_coefficient = 200;
    public static double iptg_degradation_coefficient = 0;
    public static double iptg_permeation_coefficient = 0.00001;

    public static double c12_diffusion_coefficient = 200;
    public static double c12_degradation_coefficient = 0;
    public static double c12_permeation_coefficient = 0.00001;

    public static double c4_diffusion_coefficient = 200;
    public static double c4_degradation_coefficient = 0;
    public static double c4_permeation_coefficient = 0.00001;

    // simbiotics time step
    public static double simbiotics_timestep = 0.01;

    // sbml time step values
    public static double sbml_submodel_period = 0.1;
    public static double sbml_submodel_timestep = 0.01;

    // colour amplifier value (just for drawing the cells green)
    public static double gfp_amplifier = 1e26;

    // cell initial position mode
    public static Distribution distribution = Distribution.ROWS;

    // number of cells (only valid for 'distribution = Distribution.MIXED')
    public static int num_of_detectors = 30;
    public static int num_of_processors = 30;
    public static int num_of_reporters = 30;

    // rows of cells (only valid for 'distribution = Distribution.ROWS')
    public static int detector_rows = 6;
    public static int processor_rows = 3;
    public static int reporter_rows = 3;

    // pipetting IPTG
    public static double time_to_pipette = 2.0;
    public static double pipette_amount = 0.1;
    public static double pipette_x = 0.0;
    public static double pipette_y = 0.0;
    public static double pipette_z = 0.0;
    public double[] pipette_position = new double[]{pipette_x, pipette_y, pipette_z};



    //////////////////////////////////////////////////////////
    //////////       Build  the model               //////////
    //////////////////////////////////////////////////////////

    public void build(){

        SimbioticsConfig.view_width = 800;
        SimbioticsConfig.view_height = 600;

        // define the time step
        defineConstant("TIME_STEP", simbiotics_timestep);

        // set the results directory
        defineResultsDirectory(results_directory);


        //////////////////////////////////////////////////////////
        //////////       Define the world setup         //////////
        //////////////////////////////////////////////////////////

        defineWorldSize(world_x, world_y, world_z);
        definePhysics(
                _3D ?
                new StandardPhysics(new Brownian(brownian_constant), new Friction(friction_constant)) :
                new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Brownian(brownian_constant), new Friction(friction_constant))
        );
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(grid_depth));


        //////////////////////////////////////////////////////////
        //////////       Define the chemicals           //////////
        //////////////////////////////////////////////////////////

        defineChemicalSpecies(new Chemical("IPTG", iptg_diffusion_coefficient, iptg_degradation_coefficient));
        defineChemicalSpecies(new Chemical("C12", c12_diffusion_coefficient, c12_degradation_coefficient));
        defineChemicalSpecies(new Chemical("C4", c4_diffusion_coefficient, c4_degradation_coefficient));
        defineChemicalSpecies(new Chemical("sfGFP"));


        //////////////////////////////////////////////////////////
        //////////   Define the cell behaviour modules  //////////
        //////////////////////////////////////////////////////////

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("IPTG", "passive", iptg_permeation_coefficient);
        membrane.addSubstanceTransport("C12", "passive", c12_permeation_coefficient);
        membrane.addSubstanceTransport("C4", "passive", c4_permeation_coefficient);
        defineCellBehaviour(membrane, "membrane");

        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/IPTG_detector-dCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_detector");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/Blank_processing-pCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_processor");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/sfGFP_Reporter-rCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_output");
        defineCellBehaviour(new Reporter("sfGFP", gfp_amplifier), "gfp_reporter");

        //////////////////////////////////////////////////////////
        //////////     Define the cell species          //////////
        //////////////////////////////////////////////////////////

        defineCellSpecies(new CellSpecies("detector", Color.RED, new Sphere(), "membrane", "sbml_detector"));
        defineCellSpecies(new CellSpecies("processor", Color.BLUE, new Sphere(), "membrane", "sbml_processor"));
        defineCellSpecies(new CellSpecies("reporter", Color.YELLOW, new Sphere(), "membrane", "sbml_output", "gfp_reporter"));


        //////////////////////////////////////////////////////////
        //////////     Define the cell populations      //////////
        //////////////////////////////////////////////////////////

        double x_interval = World.getInstance().getGridCellSize(Axis.X);
        double z_interval = World.getInstance().getGridCellSize(Axis.Z);
        double x_spacing = x_interval / 3;
        double z_spacing = z_interval / 3;
        Spacing spacing = new Spacing(new double[]{x_spacing, 1.0, z_spacing});

        double[] detector_area = new double[]{detector_rows * x_spacing, 1.0, 50.0};
        double[] detector_area_center = new double[]{(-world_x/2 + detector_area[0]/2) - (x_spacing/2), 0.0, z_spacing/2};
        Area detector_zone = new Area(detector_area_center, detector_area);
        double[] detector_max_bounds = detector_zone.getMaxs();

        double[] processor_area = new double[]{processor_rows * x_spacing, 1.0, 50.0};
        double[] processor_area_center = new double[]{(detector_max_bounds[0] + processor_area[0]/2), 0.0, z_spacing/2};
        Area processor_zone = new Area(processor_area_center, processor_area);
        double[] processor_max_bounds = processor_zone.getMaxs();

        double[] reporter_area = new double[]{reporter_rows * x_spacing, 1.0, 50.0};
        double[] reporter_area_center = new double[]{(processor_max_bounds[0] + reporter_area[0]/2), 0.0, z_spacing/2};
        Area reporter_zone = new Area(reporter_area_center, reporter_area);

        switch(distribution){
            case MIXED:
                definePopulation("detector", num_of_detectors);
                definePopulation("processor", num_of_processors);
                definePopulation("reporter", num_of_reporters);
                break;
            case STRIPES:
                Filler.fillArea(this, new Area(new double[]{-15.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.5, 1.0, 2.5}), "detector");
                Filler.fillArea(this, new Area(new double[]{5.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.5, 1.0, 2.5}), "processor");
                Filler.fillArea(this, new Area(new double[]{25.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.5, 1.0, 2.5}), "reporter");
                break;
            case ROWS:
                Filler.fillArea(this, detector_zone, spacing, "detector");
                Filler.fillArea(this, processor_zone, spacing, "processor");
                Filler.fillArea(this, reporter_zone, spacing, "reporter");
                break;
        }

        defineSchedule(new PipetteEvent("IPTG", pipette_position, time_to_pipette, pipette_amount), "pipette_iptg");

        //////////////////////////////////////////////////////////
        //////////       Data collection and camera     //////////
        //////////////////////////////////////////////////////////

        if(export){
            Sampler sampler = new Sampler(sample_period);
            sampler.addSample(new WorldTime(), "world_time");
            sampler.addSample(new ExecutionTime(), "execution_time");
            sampler.addSample(new CellNumber("detector"), "detector_count");
            sampler.addSample(new CellNumber("processor"), "processor_count");
            sampler.addSample(new CellNumber("reporter"), "reporter_count");
            sampler.addSample(new TotalIntracellularChemicalQuantity("C4"), "intra_c4");
            sampler.addSample(new TotalIntracellularChemicalQuantity("C12"), "intra_c12");
            sampler.addSample(new TotalIntracellularChemicalQuantity("IPTG"), "intra_iptg");
            sampler.addSample(new TotalExtracellularChemicalQuantity("C4"), "extra_c4");
            sampler.addSample(new TotalExtracellularChemicalQuantity("C12"), "extra_c12");
            sampler.addSample(new TotalExtracellularChemicalQuantity("IPTG"), "extra_iptg");
            sampler.addSample(new TotalIntracellularChemicalQuantity("sfGFP"), "sfgfp");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LacI"), "LacI");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LasI"), "LasI");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LasI_DNA"), "LasI_DNA");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LasI_DNA_LacI"), "LasI_DNA_LacI");
            defineExporter(sampler, "sample_data");
            defineSchedule(new ExportPeriodically(sample_period), "exporter");

            GridSampler image_exporter = new GridSampler(sample_period);
            image_exporter.addSample(new GridExtracellularConc("IPTG"));
            image_exporter.addSample(new GridExtracellularConc("C4"));
            image_exporter.addSample(new GridExtracellularConc("C12"));

            image_exporter.addSample(new GridIntracellularConc("IPTG"));
            image_exporter.addSample(new GridIntracellularConc("C4"));
            image_exporter.addSample(new GridIntracellularConc("C12"));
            image_exporter.addSample(new GridIntracellularConc("sfGFP"));
            image_exporter.setFrameAxis(Axis.Y);
            defineExporter(image_exporter, "chemicals_exporter");
        }

        if(record){
            Camera camera = new Camera(SimbioticsConfig.results_dir + "test_vid", frame_interval);
            camera.setFrameRate(frames_per_second);
            defineDevice(camera, "camera");
        }
    }
}