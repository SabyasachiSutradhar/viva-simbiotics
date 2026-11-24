package simbiotics.library.models.pulse_generator.july.pulse.formation.core;

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.cell_sampler.CellChemicalExporter;
import simbiotics.library.initial_conditions.InitialPopulationFromImage;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.structures.*;
import simbiotics.core.solvers.SolverManager;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.OctreeNeighbourDrawer;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.devices.chemicals.grid_samples.*;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs.FORM_PulserGRNRelay;
import simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs.FORM_SenderGRN;
import simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs.FORM_PulserGRN;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 17/01/17.
 */
public class FORM_BaseModel extends Model {
    public static void main(String[] args){
        try{
            ParameterTemplateGenerator.writeParameterTemplate(FORM_BaseModel.class);
        }catch(IllegalAccessException e){
            e.printStackTrace();
        }
        initialise(FORM_BaseModel.class);
    }

    enum FORM_Shape {
        LINEAR, RADIAL, ORGANIC, COLONY, FLAT
    }

    //////////////////////////////////////////////

    public static FORM_Shape form_shape = FORM_Shape.LINEAR;

    //////////////////////////////////////////////

   // public static String results_dir = "/home/jonny/project/biofilm/results/FORMATION/test/";
    //public static String geometry_image = "/home/jonny/desktop/tmp/geometry_images/21_geometry_image.csv";
    public static String geometry_image = "data/flat_population_small.csv";
    public static boolean parallel = true;
    public static boolean record = false;
    public static boolean collect_data = true;
    public static int camera_rate = 50;
    public static int pause_time = 0;
    public static double time_step = 0.1;
    public static double sample_period = 1.0;
    public static double end_time = 60;

    public static double world_x = 50;
    public static double world_y = 10;
    public static double world_z = 50;
    public static int depth = 4;

    public static int density_x = 1;
    public static int density_z = 1;

    //int organic_pulser_number = 1500;
    public static int organic_pulser_number = 2700;

    //////////////////////////////////////////////

    public static double flux_rate = 1e-2;
    public static double membrane_rate = 1;
    public static double diffusion_rate = 1;
    public static double degradation_rate = 0.0;

    public static double cell_diameter = 1;
    public static double num_of_sender_rows = 0;

    public static boolean is3D = false;
    public static boolean chemostat = true;
    public static boolean chemostat_oneshot = true;
    public static boolean relay = true;
    public static boolean noise = false;
    public static double noise_amount = 0.01;

    //////////////////////////////////////////////

    public static double sender_velocity_constant = 100.0;
    public static double sender_degradation_constant = 0.5;

    //////////////////////////////////////////////

    public static double pulser_grn_k1 = 0.6; // protein translation (nil -> LuxR)
    public static double pulser_grn_k2 = 0.01; // protein degradation (LuxR -> nil)
    public static double pulser_grn_k3 = 0.5; // protein activation rate (LuxR + AHL -> LuxRAHL)
    public static double pulser_grn_k4 = 0.001; // activated protein degradation (LuxRAHL -> nil)

    public static double pulser_grn_v1 = 0.5; // gfp production
    public static double pulser_grn_k6 = 0.5; // gfp degradation
    public static double pulser_grn_k7 = 1e-3; // affinity between activated protein and gfp gene (activated protein binding to GFP promoter - michealis menten)

    public static double pulser_grn_v3 = 1.0; // LuxI production
    public static double pulser_grn_v2 = 0.06; // CI production
    public static double pulser_grn_k8 = 0.0001; // affinity between repressor (CI) and gfp gene

    public static double pulser_grn_k9 = 1.0;    // signal production
    public static double pulser_grn_k10 = 0.5;   // signal degradation
    public static double pulser_grn_k11 = 1e-5;   // lurahl affinity for LuxI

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
        if(World.getInstance().getWorldTime() >= end_time)
            Simbiotics.saveAndExit();
        if(n++ == 0){
            saveToJSON("/home/jonny/project/biofilm/examples/models/form_basemodel .json");
            World.pause(pause_time);
        }
        if(!switched_off){
            if(chemostat_oneshot && World.getInstance().getWorldTime() > 0){
                ((Chemostat) getDevice("chemostat")).active = false;
                switched_off = true;
            }
        }
    }

    public void build(){

        SolverManager.setSolverActive("collisions", false);

        // CONSTANTS
        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);

        SimbioticsConfig.parallel = parallel;
       // SimbioticsConfig.results_dir = results_dir;


        // ENVIRONMENT
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(is3D ? new StandardPhysics(new Collisions(), new Gravity(30.0), new Friction(5.0)) : new StandardPhysics2D(new Pair(Axis.Y, 0.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(depth));
        loadIntervals();

        // CHEMICALS
        defineChemicalSpecies(new Chemical("AHL", diffusion_rate, degradation_rate));

        // MORPHOLOGY
        defineMorphology(new CoccusMorphology(cell_diameter/2), "sphere");

        // SENDER
        FORM_SenderGRN sender_grn = new FORM_SenderGRN();
        sender_grn.velocity_constant = sender_velocity_constant;
        sender_grn.degradation_constant = sender_degradation_constant;
        sender_grn.noise = noise;
        sender_grn.noise_amount = noise_amount;
        defineCellBehaviour(sender_grn, "sender_grn");
        Membrane sender_membrane = new Membrane();
        sender_membrane.addSubstanceTransport("AHL", "passive", membrane_rate);
        defineCellBehaviour(sender_membrane, "sender_membrane");
        defineCellSpecies(new CellSpecies("sender", Color.BLUE, "sphere", "sender_grn", "sender_membrane"));

        // PULSER
        FORM_PulserGRNRelay pulser_relay_grn = new FORM_PulserGRNRelay();
        pulser_relay_grn.noise = noise;
        pulser_relay_grn.noise_amount = noise_amount;
        pulser_relay_grn.k1 = pulser_grn_k1;
        pulser_relay_grn.k2 = pulser_grn_k2;
        pulser_relay_grn.k3 = pulser_grn_k3;
        pulser_relay_grn.k4 = pulser_grn_k4;
        pulser_relay_grn.k6 = pulser_grn_k6;
        pulser_relay_grn.k7 = pulser_grn_k7;
        pulser_relay_grn.k8 = pulser_grn_k8;
        pulser_relay_grn.k10 = pulser_grn_k10;
        pulser_relay_grn.v1 = pulser_grn_v1;
        pulser_relay_grn.v2 = pulser_grn_v2;

        FORM_PulserGRN pulser_grn = new FORM_PulserGRN();
        pulser_grn.noise = noise;
        pulser_grn.noise_amount = noise_amount;
        pulser_grn.k1 = pulser_grn_k1;
        pulser_grn.k2 = pulser_grn_k2;
        pulser_grn.k3 = pulser_grn_k3;
        pulser_grn.k4 = pulser_grn_k4;
        pulser_grn.k6 = pulser_grn_k6;
        pulser_grn.k7 = pulser_grn_k7;
        pulser_grn.k8 = pulser_grn_k8;
        pulser_grn.v1 = pulser_grn_v1;
        pulser_grn.v2 = pulser_grn_v2;
        pulser_grn.k10 = pulser_grn_k10;

        defineCellBehaviour(relay ? pulser_relay_grn : pulser_grn, "pulser_grn");
        Membrane pulser_membrane = new Membrane();
        pulser_membrane.membrane_fluxes.add(new MembraneFlux("AHL", membrane_rate, true, false));
        defineCellBehaviour(pulser_membrane, "pulser_membrane");
        defineCellSpecies(new CellSpecies("pulser", Color.RED, "sphere", "pulser_grn", "pulser_membrane"));


        // ROD
        Sphere sphere = new Sphere(1.0);
        sphere.setDensityByTargetMass(1.0);
        BacillusMorphology rod_morphology = new BacillusMorphology();
        rod_morphology.addBluePrint(new BluePrint(new Position(0.0, 0.0, 0.0), "sphere"));
        rod_morphology.addBluePrint(new BluePrint(new Position(1.0, 0.0, 0.0), "sphere"));
        defineMorphology(rod_morphology, "capsular");
        defineCellSpecies(new CellSpecies("pulser_rod", Color.RED, "capsular", "pulser_grn", "pulser_membrane"));

        // \
        defineSystem();

        Sampler sampler = new Sampler(sample_period);
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new CellNumber("pulser"), "pulser_cells");
        sampler.addSample(new TotalChemicalQuantity("AHL"), "total_ahl");
        sampler.addSample(new AverageCellularState("GFP"), "avg_gfp");
        sampler.addSample(new TotalCellularState("GFP"), "total_gfp");
        //sampler.addSample(new FORMATION_PulseVelocity((xGridPositionalSample) positional), "pulse_velocity");
        defineExporter(sampler, "sample_data");

        if(collect_data){
            // ANALYSIS
            GridSampler chemical_capturer = new GridSampler(sample_period);
            iGridSample extracellular_chemical_sample = new GridExtracellularConc();
            iGridSample intracellular_chemical_sample = new GridIntracellularConc();
            iGridSample cellular_state_sample = new GridCellState("GFP");
            iGridSample positional = new GridPositionalSample("GFP");
            chemical_capturer.setFrameAxis(Axis.Y);
            //chemical_capturer.addSample(extracellular_chemical_sample);
            //chemical_capturer.addSample(intracellular_chemical_sample);
            chemical_capturer.addSample(cellular_state_sample);
            chemical_capturer.addSample(positional);
            chemical_capturer.includeExporterName(false);
            defineExporter(chemical_capturer, "chemicals");
            defineExporter(new CellChemicalExporter(sample_period, "GFP"), "gfp_intracellular");



            defineExporter(new GeometryImageExporter(sample_period), "geometry_image");
            //defineExporter(new PopulationImageExporter(sample_period), "population_image");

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
        if(record)
            defineDevice(new Camera(SimbioticsConfig.results_dir + "pulse.avi", camera_rate), "camera");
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
    }

    public void defineFlat(){
        if(chemostat)
            createChemostat();
        else
            createPointSource();
        defineInitialCondition(new InitialPopulationFromImage("pulser", geometry_image, false), "initial_colony");
    }

    public void defineColony(){
        if(chemostat)
            createPointSource();
        else
            defineOrganicSenders();
        defineInitialCondition(new InitialPopulationFromImage("pulser_rod", geometry_image, true), "initial_colony");
    }

    public void defineOrganic(){
        if(chemostat)
            createChemostat();
        else
            defineOrganicSenders();
        defineOrganicPulsers();
    }

    public void defineLinear(){
        if(chemostat)
            createChemostat();
        else
            defineSenders();
        definePulsers();
    }

    public void defineRadial(){
        if(chemostat)
            createPointSource();
        else
            defineSendersAtCircular(center_x, center_z, thickness);
        fillSpaceWith("pulser");
    }

    public void createChemostat(){
        ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
        fluxes.add(new ChemicalFlux("AHL", flux_rate));
        defineDevice(new Chemostat(fluxes, new EnvironmentInterface(Axis.X, AxisFace.MIN)), "chemostat");
    }

    public void createPointSource(){
        ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
        fluxes.add(new ChemicalFlux("AHL", flux_rate));
        defineDevice(new ChemicalSource(source_position, fluxes), "chemostat");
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
            defineCellAtPosition("pulser", position);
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
                defineCellAtPosition("pulser", position);
            }
    }

    public void fillSpaceWith(String species_id){
        double y = (-world_y / 2) + (cell_diameter / 2);
        for(double z = (-world_z / 2) + (interval_z / density_z); z < (world_z / 2); z += (interval_z / density_z))
            for(double x = (-world_x / 2) + (interval_x / density_x); x < (world_x / 2); x += (interval_x / density_x)){
                double[] position = new double[]{x, y, z};
                defineCellAtPosition("pulser", position);
            }

    }

    public void defineMixed(int senders, int pulsers){
        definePopulation("sender", senders);
        World.pause(1000);
        fillSpaceWith("pulser");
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
