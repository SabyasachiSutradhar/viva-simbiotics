package simbiotics.verification.diffusion;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.devices.chemicals.grid_samples.GridExtracellularConc;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.exporters.chemicals.MicrosensorRadialExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.ChemicalFlux;

/**
 * Created by jonny on 17/01/17.
 */
public class VER_RadialSource extends Model {
    public static void main(String[] args){
        SimbioticsConfig.load_sbml = false;
        try {
            ParameterTemplateGenerator.writeParameterTemplate(VER_RadialSource.class);
        } catch (IllegalAccessException e) {
            e.printStackTrace();
        }
        initialise(VER_RadialSource.class);
    }

   // public static String file_path = "/home/jonny/project/biofilm/results/HYDRA/CIVIL_2D_RadialDiffuse/";
    public static double sample_time = 1;
    public static boolean _2D = false;

    public static double world_size = 200;
    public static double voxel_max_size = 2.5;
    public static double time_step = 0.01;
    public static int grid_depth = 4;

    public static double flux_rate = 1e-15;
    public static double diffusion_rate = 10;
    public static double degradation_rate = 0.0;

    public static double initial_concentration = 100;

    public static boolean radial_interploted = false;


    public void build(){

        // define domain and physical laws
        defineWorldSize(world_size);
        definePhysics(_2D ? new StandardPhysics2D() : new StandardPhysics());
        defineConstant("TIME_STEP", time_step);

        // define diffusion laws and chemical species
        defineDiffusion(new StandardDiffusion(grid_depth));
        defineChemicalSpecies(new Chemical("S1", diffusion_rate, degradation_rate));


        // define chemical source
        defineDevice(new ChemicalSource(Maths.generateEmpty3DVector(), new ChemicalFlux("S1", flux_rate)), "source");

        // define analysis equipment
        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new TotalChemicalQuantity("S1"), "total_S1");
        defineExporter(sampler, "total_S1");

        defineDevice(new Microsensor(world_size / 2, voxel_max_size, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z), "microsensor");
        defineExporter(new MicrosensorExporter("microsensor", "S1", sample_time), "microsensor_data");

        MicrosensorRadialExporter radial = new MicrosensorRadialExporter(sample_time);
        radial.setDeviceKey("microsensor");
        radial.source_position = new double[]{0.0, 0.0, 0.0};
        radial.chemical_id = "S1";
        radial.resolution = World.getInstance().getGridCellSize(Axis.X);
        radial.interpolated = radial_interploted;
        defineExporter(radial, "radial_concentration");

        MicrosensorRadialExporter radial_interp = new MicrosensorRadialExporter(sample_time);
        radial_interp.setDeviceKey("microsensor");
        radial_interp.source_position = new double[]{0.0, 0.0, 0.0};
        radial_interp.chemical_id = "S1";
        radial_interp.resolution = World.getInstance().getGridCellSize(Axis.X);
        radial_interp.interpolated = true;
        defineExporter(radial_interp, "radial_interpolated_concentration");

        GridSampler chemical_capturer = new GridSampler(sample_time);
        iGridSample extracellular_chemical_sample = new GridExtracellularConc();
        chemical_capturer.setFrameAxis(Axis.Y);
        chemical_capturer.addSample(extracellular_chemical_sample);
        chemical_capturer.includeExporterName(false);
        defineExporter(chemical_capturer, "grid_sampler");

        defineSchedule(new ExportPeriodically(sample_time), "exporter");
    }

   /* int m = 0;
    public void prestep(){
        if(m++ == 0)
            this.saveToJSON("/home/jonny/project/biofilm/gui/civil_radial3d.json");
        if(World.getInstance().getWorldTime() > end_time) {
            FileManager.saveModelFile(this.getClass());
            Simbiotics.saveAndExit();
        }

    }*/

}