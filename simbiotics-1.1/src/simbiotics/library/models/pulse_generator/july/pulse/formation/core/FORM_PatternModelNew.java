package simbiotics.library.models.pulse_generator.july.pulse.formation.core;

import cx3dp.utilities.Matrix;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.core.solvers.SolverManager;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.devices.chemicals.grid_samples.GridExtracellularConc;
import simbiotics.library.devices.chemicals.grid_samples.GridIntracellularConc;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.initial_conditions.InitialPopulationFromImage;
import simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs.FORM_PatternGRN;
import simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs.FORM_PatternThresholdGRN;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.visualisation.graphics.drawers.OctreeNeighbourDrawer;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 17/01/17.
 */
public class FORM_PatternModelNew extends Model {
    public static void main(String[] args){
        try{
            ParameterTemplateGenerator.writeParameterTemplate(FORM_PatternModelNew.class);
        }catch(IllegalAccessException e){
            e.printStackTrace();
        }
        initialise(FORM_PatternModelNew.class);
    }

    enum FORM_Shape {
        LINEAR, RADIAL, ORGANIC, COLONY, FLAT
    }

    enum FORM_Initial {
        IMAGE, COVERED
    }

    //////////////////////////////////////////////

    public static FORM_Shape form_shape = FORM_Shape.RADIAL;
    public static FORM_Initial initial_condition = FORM_Initial.IMAGE;

    //////////////////////////////////////////////

   // public static String results_dir = "/home/jonny/project/biofilm/results/FORMATION/test/";
    //public static String geometry_image = "/home/jonny/desktop/tmp/geometry_images/21_geometry_image.csv";
    public static String geometry_image = "data/flat_population.csv";
    public static boolean parallel = true;
    public static boolean record = false;
    public static int camera_rate = 50;
    public static int pause_time = 0;
    public static double time_step = 0.1;
    public static double sample_period = 10.0;
    public static double end_time = 100;

    public static double world_x = 100;
    public static double world_y = 1;
    public static double world_z = 100;
    public static int depth = 6;

    public static int density_x = 1;
    public static int density_z = 1;

    //int organic_pulser_number = 1500;
    public static int organic_pulser_number = 3000;

    public static boolean osmotic = true;
    public static boolean poisson = false;
    public static boolean interpolated = false;

    //////////////////////////////////////////////

    public static String input_chemical = "S1";
    public static double initial_concentration = 0.01;

    public static double colour_factor = 1e10;
    public static double flux_rate = 1e-15;
    public static double membrane_rate = 0.1;
    public static double diffusion_rate = 0.00001;
    public static double degradation_rate = 10.0;

    public static double cell_diameter = 1;
    public static double num_of_sender_rows = 0;

    public static boolean export_data = false;
    public static boolean source = false;
    public static boolean use_threshold = false;
    public static boolean is3D = false;
    public static boolean chemostat = false;
    public static boolean chemostat_oneshot = true;
    public static boolean noise = false;
    public static double noise_amount = 0.01;

    //////////////////////////////////////////////

    //////////////////////////////////////////////

    public static double v1 = 0.01; // max velocity of R1 and R2 production
    public static double v2 = 0.1; // max velocity of F1 and F2 production
    public static double v3 = 0.1; // max velocity of P1 and P2
    public static double v4 = 0.01; // max velocity of Rep1 and Rep2
    public static double kp = 2e-6; // signal production rate
    public static double kd = 0.1; // decay rate
    public static double kc = 0.01; // complex formation rate (activation or R1 and R2)
    public static double ki = 1e-18; // lower = faster inhibition (HALF SATURATION FOR INHIBITION)
    public static double km = 1e-18; // lower = faster activation (HALF SATURATION FOR ACTIVATION)
    public static double e = 0;

    public static double threshold = 1e-20;

    public static double r_decay = 100;
    public static double s_decay = 0.001;

   /* public static double v1 = 0.01; // max velocity of R1 and R2 production
    public static double v2 = 0.1; // max velocity of F1 and F2 production
    public static double v3 = 0.1; // max velocity of P1 and P2
    public static double v4 = 0.01; // max velocity of Rep1 and Rep2
    public static double kp = 0.001; // signal production rate
    public static double kd = 0.1; // decay rate
    public static double kc = 0.01; // complex formation rate (activation or R1 and R2)
    public static double ki = 2e-15; // lower = faster inhibition (HALF SATURATION FOR INHIBITION)
    public static double km = 1e-15; // lower = faster activation (HALF SATURATION FOR ACTIVATION)
    public static double e = 0;

    public static double threshold = 1e-20;

    public static double r_decay = 110;
    public static double s_decay = 0.001;*/

    //////////////////////////////////////////////

    private double interval_x;
    private double interval_y;
    private double interval_z;
    private double offset_x = 0;
    private double offset_z = 0;
    private ArrayList<double[]> occupied_positions = new ArrayList<>();

    private double center_x = 0;
    private double center_z = 0;
    private int thickness = 4;
    private double[] source_position = Maths.generateEmpty3DVector();

    //////////////////////////////////////////////

    boolean switched_off = false;
    int n = 0;

    public void prestep(){
        if(n++ == 0)
            World.pause(pause_time);

        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();

        if(!switched_off){
            if(chemostat_oneshot && World.getInstance().getWorldTime() > 0){
                if(getDevice("chemostat") != null){
                    ((Chemostat) getDevice("chemostat")).active = false;
                    switched_off = true;
                }
            }
        }
    }

    public void build(){

        SolverManager.setSolverActive("physics", false);

        // CONSTANTS
        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);

        SimbioticsConfig.parallel = parallel;
       // SimbioticsConfig.results_dir = results_dir;


        // ENVIRONMENT
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(is3D ? new StandardPhysics() : new StandardPhysics2D(new Pair(Axis.Y, 0.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(depth));
        loadIntervals();

        // CHEMICALS
        defineChemicalSpecies(new Chemical("S1", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("S2", diffusion_rate, degradation_rate));

        // RECEIVER
        FORM_PatternThresholdGRN pattern_threshold = new FORM_PatternThresholdGRN();
        pattern_threshold.colour_factor = colour_factor;
        pattern_threshold.v1 = v1;
        pattern_threshold.v2 = v2;
        pattern_threshold.v3 = v3;
        pattern_threshold.v4 = v4;
        pattern_threshold.kp = kp;
        pattern_threshold.kd = kd;
        pattern_threshold.kc = kc;
        pattern_threshold.ki = ki;
        pattern_threshold.km = km;
        pattern_threshold.e = e;
        pattern_threshold.threshold = threshold;
        pattern_threshold.r_decay = r_decay;
        pattern_threshold.s_decay = s_decay;

        FORM_PatternGRN pattern = new FORM_PatternGRN();
        pattern.colour_factor = colour_factor;
        pattern.v1 = v1;
        pattern.v2 = v2;
        pattern.v3 = v3;
        pattern.v4 = v4;
        pattern.kp = kp;
        pattern.kd = kd;
        pattern.kc = kc;
        pattern.ki = ki;
        pattern.km = km;
        pattern.e = e;
        pattern.r_decay = r_decay;
        pattern.s_decay = s_decay;

        defineMorphology(new CoccusMorphology(cell_diameter / 2), "sphere");
        defineCellBehaviour(use_threshold ? pattern_threshold : pattern, "gene_network");
        Membrane cell_membrane = new Membrane();
        cell_membrane.membrane_fluxes.add(new MembraneFlux("S1", membrane_rate, osmotic, poisson, interpolated));
        cell_membrane.membrane_fluxes.add(new MembraneFlux("S2", membrane_rate, osmotic, poisson, interpolated));
        defineCellBehaviour(cell_membrane, "cell_membrane");
        defineCellSpecies(new CellSpecies("receiver", Color.BLUE, "sphere", "cell_membrane", "gene_network"));

        // ROD
        Sphere sphere = new Sphere(1.0);
        sphere.setDensityByTargetMass(1.0);
        BacillusMorphology rod_morphology = new BacillusMorphology(1.0);
        defineMorphology(rod_morphology, "rod");
        defineCellSpecies(new CellSpecies("receiver_rod", Color.RED, "rod", "cell_membrane", "gene_network"));

        // INITIALISATION
        defineSystem();

        if(export_data){
            // ANALYSIS
            GridSampler chemical_capturer = new GridSampler(sample_period);
            iGridSample extracellular_chemical_sample = new GridExtracellularConc();
            iGridSample intracellular_chemical_sample = new GridIntracellularConc();
            //iGridSample cellular_state_sample = new GridCellState("F1");
            //iGridSample cellular_state_sample2 = new GridCellState("F2");
            //iGridSample positional = new GridPositionalSample("F2");
            //iGridSample positional2 = new GridPositionalSample("F2");
            chemical_capturer.setFrameAxis(Axis.Y);
            //chemical_capturer.addSample(extracellular_chemical_sample);
            //chemical_capturer.addSample(intracellular_chemical_sample);
            //chemical_capturer.addSample(cellular_state_sample);
            //chemical_capturer.addSample(cellular_state_sample2);
            //chemical_capturer.addSample(positional);
            //chemical_capturer.addSample(positional2);
            chemical_capturer.includeExporterName(false);
            //defineExporter(chemical_capturer, "chemicals");

            Sampler sampler = new Sampler(sample_period);
            sampler.addSample(new WorldTime(), "world_time");
            sampler.addSample(new ExecutionTime(), "exec_time");
            sampler.addSample(new TotalChemicalQuantity("S1"), "total_ahl");
            sampler.addSample(new TotalChemicalQuantity("S2"), "total_ahl");
            defineExporter(sampler, "sample_data");

            defineExporter(new GeometryImageExporter(sample_period), "geometry_image");

            // DRAWERS
            double[] resolution = World.getInstance().getGridResolutionValues();
            double[] offset = new double[3];
            offset[0] = resolution[0] / 2;
            offset[1] = resolution[1] / 2;
            offset[2] = resolution[2] / 2;
            double[] position = Maths.generateEmpty3DVector();
            position = World.getInstance().getMinBounds();
            defineDrawer(new OctreeNeighbourDrawer(Matrix.add(position, offset)));

            defineSchedule(new ExportPeriodically(sample_period, true), "periodic_exportationality");
        }
        if(SimbioticsConfig.gui && record)
            defineDevice(new Camera(SimbioticsConfig.results_dir + "pattern.avi", camera_rate), "camera");
    }

    public void defineSystem(){
        switch(form_shape){
            case LINEAR:
                defineLinear();
                break;
            case RADIAL:
                defineRadial();
                break;
            case ORGANIC:
                defineOrganic();
                break;
            case COLONY:
                defineColony();
                break;
            case FLAT:
                defineFlat();
                break;
        }
        defineCells();
    }

    public void defineCells(){
        switch(initial_condition){
            case IMAGE:
                defineInitialCondition(new InitialPopulationFromImage("receiver", geometry_image, false), "initial_colony");
                break;
            case COVERED:
                fillSpaceWith("receiver");
                break;
        }
    }

    public void defineFlat(){
        if(chemostat)
            createChemostat();
        else
            createPointSource();
        //defineInitialCondition(new InitialPopulationFromImage("receiver", geometry_image, false), "initial_colony");
    }

    public void defineColony(){
        if(chemostat)
            if(source) createPointSource(); else createInitialConcentration();
        //else
            //defineOrganicSenders();
        //definePopulation("receiver_rod", CellLoader.generatePopulation(geometry_image));
    }

    public void defineOrganic(){
        if(chemostat)
            createChemostat();
        //else
            //defineOrganicSenders();
        //defineOrganicPulsers();
    }

    public void defineLinear(){
        if(chemostat)
            createChemostat();
        //else
            //defineSenders();
        //definePulsers();
    }

    public void defineRadial(){
        if(chemostat)
            if(source) createPointSource(); else createInitialConcentration();
        //else
            //defineSendersAtCircular(center_x, center_z, thickness);
        //fillSpaceWith("receiver");
    }

    public void createChemostat(){
        ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
        fluxes.add(new ChemicalFlux(input_chemical, flux_rate));
        defineDevice(new Chemostat(fluxes, new EnvironmentInterface(Axis.X, AxisFace.MIN)), "chemostat");
    }

    public void createPointSource(){
        ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
        fluxes.add(new ChemicalFlux(input_chemical, flux_rate));
        defineDevice(new ChemicalSource(source_position, fluxes), "source");
    }

    public void createInitialConcentration(){
        defineInitialChemicalConcentration(Maths.generateEmpty3DVector(), new Pair(input_chemical, initial_concentration));
    }


    public void loadIntervals(){
        interval_x = World.getInstance().getGridCellSize(Axis.X);
        interval_y = World.getInstance().getGridCellSize(Axis.Y);
        interval_z = World.getInstance().getGridCellSize(Axis.Z);
    }

    public void defineOrganicSenders(){
        double x = -(world_x / 2) + (cell_diameter) / 2;
        double y = (-world_y / 2) + cell_diameter / 2;
        for(double i = 1; i <= num_of_sender_rows; i++)
            for(double z = -(world_z / 2) + (cell_diameter / 2); z < (world_z / 2); z += cell_diameter){
                double[] position = new double[]{x + (i * cell_diameter), y, z};
                if(!is3D)
                    position[1] = 0.0;
                defineCellAtPosition("sender", position);
                occupied_positions.add(position);
            }
    }

    public void defineOrganicPulsers(){
        for(int i = 0; i < organic_pulser_number; i++){
            double[] position = generateRandomPosition();
            while(isPositionOccupied(position))
                position = generateRandomPosition();
            defineCellAtPosition("receiver", position);
            occupied_positions.add(position);
        }
    }

    public double[] generateRandomPosition(){
        if(is3D)
            return World.getInstance().generateRandomFreePosition();
        double[] position = World.getInstance().generateRandomFreePosition();
        position[1] = 0.0;
        return position;
    }

    public void defineSenders(){
        double x = -(world_x / 2) + ((interval_x / density_x) / 2);
        double y = (-world_y / 2) + cell_diameter / 2;
        for(double i = 1; i <= num_of_sender_rows; i++)
            for(double z = -(world_z / 2) + ((interval_z / density_z) / 2); z < (world_z / 2); z += (interval_z / density_z))
                defineCellAtPosition("sender", new double[]{x + (i * (interval_x / density_x)), y, z});
    }

    public void definePulsers(){
        double y = (-world_y / 2) + (cell_diameter / 2);
        for(double z = (-world_z / 2) + ((interval_z / density_z) / 2); z < (world_z / 2); z += (interval_z / density_z))
            for(double x = (-world_x / 2) + ((num_of_sender_rows + 1) * (interval_x / density_x)) + ((interval_x / density_x) / 2); x < (world_x / 2); x += (interval_x / density_x)){
                double[] position = new double[]{x, y, z};
                defineCellAtPosition("receiver", position);
            }
    }

    public void fillSpaceWith(String species_id){
        double y = (-world_y / 2) + (cell_diameter / 2);
        for(double z = (-world_z / 2) + (interval_z / density_z); z < (world_z / 2); z += (interval_z / density_z))
            for(double x = (-world_x / 2) + (interval_x / density_x); x < (world_x / 2); x += (interval_x / density_x)){
                double[] position = new double[]{x, y, z};
                defineCellAtPosition("receiver", position);
            }

    }

    public void defineMixed(int senders, int pulsers){
        definePopulation("sender", senders);
        World.pause(1000);
        fillSpaceWith("receiver");
    }

    public void defineSendersAtCircular(double center_x, double center_z, int thickness){
        double x = center_x - (offset_x / 2) - ((thickness / 2) * interval_x);
        double z = center_z - (offset_z / 2) - ((thickness / 2) * interval_z);
        double y = 0.0;

        int clipper = 0;

        for(double i = 0; i < thickness; i++){
            clipper++;
            boolean clip = false;
            if(clipper == 1) clip = true;
            if(clipper == thickness) clip = true;

            int clipper_inner = 0;

            for(double j = 0; j < thickness; j++){
                clipper_inner++;
                if(clip){
                    if(clipper_inner == 1) continue;
                    if(clipper_inner == thickness) continue;
                }

                double[] position = new double[]{x + (i * interval_x), y, z + (j * interval_z)};
                occupied_positions.add(position);
                defineCellAtPosition("sender", position);
            }
        }
    }

    public boolean isPositionOccupied(double[] position){
        for(double[] sender_position : occupied_positions){
            if(position[0] == sender_position[0] && position[1] == sender_position[1] && position[2] == sender_position[2])
                return true;
            if(Matrix.norm(Matrix.subtract(sender_position, position)) < cell_diameter)
                return true;
        }
        return false;
    }

}
