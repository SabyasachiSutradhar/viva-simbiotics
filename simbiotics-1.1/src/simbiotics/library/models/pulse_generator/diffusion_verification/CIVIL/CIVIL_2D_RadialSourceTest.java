package simbiotics.library.models.pulse_generator.diffusion_verification.CIVIL;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.devices.chemicals.grid_samples.GridExtracellularConc;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.exporters.chemicals.MicrosensorRadialExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.FileManager;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;

/**
 * Created by jonny on 17/01/17.
 */
public class CIVIL_2D_RadialSourceTest extends Model {
    public static void main(String[] args){

        try {
            ParameterTemplateGenerator.writeParameterTemplate(CIVIL_2D_RadialSourceTest.class);
        } catch (IllegalAccessException e) {
            e.printStackTrace();
        }
        initialise(CIVIL_2D_RadialSourceTest.class);
    }

   // public static String file_path = "/home/jonny/project/biofilm/results/HYDRA/CIVIL_2D_RadialDiffuse/";
    public static double sample_time = 1;
    public static double end_time = 100;

    public static double world_size = 200;
    public static double voxel_max_size = 2.5;
    public static double time_step = 0.01;
    public static int grid_depth = 6;

    public static double diffusion_rate = 10;
    public static double degradation_rate = 0.0;

    public static double initial_concentration = 100;

    public static boolean radial_interploted = false;


    public void build(){


        SimbioticsConfig.load_sbml = false;
        // define domain and physical laws
        defineWorldSize(world_size);
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0)));
        defineConstant("TIME_STEP", time_step);

        // define diffusion laws and chemical species
        defineDiffusion(new StandardDiffusion(grid_depth));
        //defineDiffusion(new StandardDiffusion(world_size, voxel_max_size));
        defineChemicalSpecies(new Chemical("S1", diffusion_rate, degradation_rate));

        // file path
      //  file_path += "dif"+diffusion_rate+"_deg"+degradation_rate+"_x"+World.getInstance().getGridCellSize(Axis.X)+"_dur"+end_time+"/";
      //  SimbioticsConfig.results_dir = file_path;
     //   FileManager.createDirectoryIfNonExistant(file_path);
        FileManager.createDirectoryIfNonExistent(SimbioticsConfig.results_dir);

        // define chemical source
        defineChemicalInterface(new ChemicalSource(Maths.generateEmpty3DVector(), new ChemicalFlux("S1", 1)), "source");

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
        defineExporter(radial, "microsensor_radial_data");

        MicrosensorRadialExporter radial_fine = new MicrosensorRadialExporter(sample_time);
        radial_fine.setDeviceKey("microsensor");
        radial_fine.source_position = new double[]{0.0, 0.0, 0.0};
        radial_fine.chemical_id = "S1";
        radial_fine.resolution = 1;
        radial_fine.interpolated = true;
        defineExporter(radial_fine, "microsensor_radial_fine_interp_data");

        GridSampler chemical_capturer = new GridSampler(sample_time);
        iGridSample extracellular_chemical_sample = new GridExtracellularConc();
        chemical_capturer.setFrameAxis(Axis.Y);
        chemical_capturer.addSample(extracellular_chemical_sample);
        chemical_capturer.includeExporterName(false);
        defineExporter(chemical_capturer, "chemicals");

        defineSchedule(new ExportPeriodically(sample_time), "exporter");
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() > end_time) {
            FileManager.saveModelFile(this.getClass());
            Simbiotics.saveAndExit();
        }

    }

}