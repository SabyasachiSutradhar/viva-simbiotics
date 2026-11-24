package simbiotics.library.models.pulse_generator.diffusion_verification.HYDRA;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.devices.chemicals.qChemicalFieldCapturer;
import simbiotics.library.devices.chemicals.qChemicalFieldCapturerExporter;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.exporters.chemicals.MicrosensorRadialExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.physics.systems.diffusion.EfficientDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.FileManager;
import simbiotics.library.structures.Pair;

/**
 * Created by jonny on 17/01/17.
 */
public class HYDRA_2D_efficient_diffusion2 extends Model {
    public static void main(String[] args){
        initialise(HYDRA_2D_efficient_diffusion2.class);
    }

    String file_path = "/home/jonny/project/biofilm/results/HYDRA/2D/efficient_diffusion2/";
    double sample_time = 0.1;
    double end_time = 10;
    
    double world_size = 300;
    double voxel_max_size = 10;
    double time_step = 0.01;

    double diffusion_rate = 10;
    double degradation_rate = 0.0;

    double flux_rate = 10;

    double[] source_position = {0.0, 0.0, 0.0};

    double radial_resolution = 5;
    boolean radial_interpolated = false;


    public void build(){

        FileManager.createDirectoryIfNonExistent(file_path);

        // define domain and physical laws
        defineWorldSize(world_size);
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0)));
        defineConstant("TIME_STEP", time_step);

        // define diffusion laws and chemical species
        defineDiffusion(new EfficientDiffusion(world_size, voxel_max_size));
        defineChemicalSpecies(new Chemical("S1", diffusion_rate, degradation_rate));

        // define chemical source
        defineChemicalInterface(new ChemicalSource(source_position, new ChemicalFlux("S1", flux_rate)), "source");

        // define analysis equipment
        Sampler sampler = new Sampler(file_path, sample_time);
        sampler.addSample(new TotalChemicalQuantity("S1"));
        defineExporter(sampler, "total_S1");

        defineDevice(new Microsensor(world_size / 2, voxel_max_size, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z), "microsensor");
        defineExporter(new MicrosensorExporter(file_path, "microsensor", "S1", sample_time), "microsensor_data");

        MicrosensorRadialExporter radial = new MicrosensorRadialExporter(file_path, sample_time);
        radial.setDeviceKey("microsensor");
        radial.source_position = source_position;
        radial.chemical_id = "S1";
        radial.resolution = radial_resolution;
        radial.interpolated = radial_interpolated;
        defineExporter(radial, "microsensor_radial_data");


        defineDevice(new Microsensor(world_size / 2, voxel_max_size, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z), "microsensor");

        MicrosensorRadialExporter radial2 = new MicrosensorRadialExporter(file_path, sample_time);
        radial2.setDeviceKey("microsensor");
        radial2.source_position = source_position;
        radial2.chemical_id = "S1";
        radial2.resolution = radial_resolution;
        radial2.interpolated = true;
        defineExporter(radial2, "microsensor_radial_interpolated_data");


        defineDevice(new qChemicalFieldCapturer(Axis.Y), "capturer");
        defineExporter(new qChemicalFieldCapturerExporter(file_path, sample_time, "capturer"), "capturer_data");

        defineSchedule(new ExportPeriodically(0.01), "exporter");
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }

}