package simbiotics.library.models.pulse_generator.diffusion_verification.CIVIL;

import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.devices.chemicals.grid_samples.GridExtracellularConc;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.exporters.chemicals.MicrosensorRadialExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.FileManager;
import simbiotics.library.structures.Pair;

import java.util.ArrayList;

/**
 * Created by jonny on 17/01/17.
 */
public class CIVIL_2D_LinearSourceTest extends Model {
    public static void main(String[] args){
        initialise(CIVIL_2D_LinearSourceTest.class);
    }

    String file_path = "/home/jonny/project/biofilm/results/HYDRA/2D/diffusion1/";
    double sample_time = 1;
    double end_time = 10;

    double world_size = 100;
    double voxel_max_size = 2.5;
    double time_step = 0.01;

    double diffusion_rate = 10;
    double degradation_rate = 0.0;

    double initial_concentration = 100;

    double[] source_position = {0.0, 0.0, 0.0};

    double radial_resolution = 5;
    boolean radial_interploted = false;


    public void build(){
        SimbioticsConfig.results_dir = file_path;
        FileManager.createDirectoryIfNonExistent(file_path);

        // define domain and physical laws
        defineWorldSize(world_size);
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0)));
        defineConstant("TIME_STEP", time_step);

        // define diffusion laws and chemical species
        defineDiffusion(new StandardDiffusion(world_size, voxel_max_size));
        defineChemicalSpecies(new Chemical("S1", diffusion_rate, degradation_rate));

        // define chemical source
        ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
        fluxes.add(new ChemicalFlux("S1", 1));
        defineDevice(new Chemostat(fluxes, new EnvironmentInterface(Axis.X, AxisFace.MIN)), "chemostat");

        // define analysis equipment
        Sampler sampler = new Sampler(file_path, sample_time);
        sampler.addSample(new TotalChemicalQuantity("S1"));
        defineExporter(sampler, "total_S1");

        defineDevice(new Microsensor(world_size / 2, voxel_max_size, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z), "microsensor");
        defineExporter(new MicrosensorExporter(file_path, "microsensor", "S1", sample_time), "microsensor_data");

        MicrosensorRadialExporter radial = new MicrosensorRadialExporter(sample_time);
        radial.setDeviceKey("microsensor");
        radial.source_position = source_position;
        radial.chemical_id = "S1";
        radial.resolution = radial_resolution;
        radial.interpolated = radial_interploted;
        defineExporter(radial, "microsensor_radial_data");


        GridSampler chemical_capturer = new GridSampler(sample_time);
        iGridSample extracellular_chemical_sample = new GridExtracellularConc();
        chemical_capturer.setFrameAxis(Axis.Y);
        chemical_capturer.addSample(extracellular_chemical_sample);
        chemical_capturer.includeExporterName(false);
        defineExporter(chemical_capturer, "chemicals");

        defineSchedule(new ExportPeriodically(sample_time), "exporter");
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }

}