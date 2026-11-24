package simbiotics.library.models.pulse_generator.diffusion_verification;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.exporters.chemicals.MicrosensorRadialExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.EfficientDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

/**
 * Created by jonny on 17/01/17.
 */
public class DIFFUSION_test5 extends Model {
    public static void main(String[] args){
        initialise(DIFFUSION_test5.class);
    }

    double world_x = 100;
    double world_y = 100;
    double world_z = 100;

    double x = 2;

    int depth = Maths.log2((int) (world_x / 2));
    double sample_time = 1;
    double offset = 0.0001;

    double radius = world_x - (2*offset);

    boolean parallel = true;
    double time_step = 0.01;
    double diffusion_constant = 0.5;
    double degradation_constant = 0;
    double flux_rate = 1;

    double x_res = world_x / (Math.pow(2, depth));
    double y_res = world_y / (Math.pow(2, depth));
    double z_res = world_z / (Math.pow(2, depth));

    double[] source_position = new double[]{x_res / 2, y_res / 2, z_res / 2};
    double initial_concentration = 100;

    public void build(){

        // CONSTANTS and CONFIG
        Constants.defineConstant("TIME_STEP", time_step);
        SimbioticsConfig.parallel = parallel;

        // ENVIRONMENT
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new EfficientDiffusion(world_x, x));

        // CHEMICALS
        defineChemicalSpecies(new Chemical("S1", diffusion_constant, degradation_constant));
        defineChemicalInterface(new ChemicalSource(new double[]{x_res / 2, y_res / 2, z_res / 2}, new ChemicalFlux("S1", flux_rate)), "S1_source");

        // DEVICES
        Microsensor microsensor = new Microsensor(radius-x_res, x_res, new double[]{(-world_x/2) + x_res + (x_res/2), y_res/2, z_res/2}, Axis.X);
        microsensor.setInterpolated(false);
        defineDevice(microsensor, "microsensor");

        Microsensor microsensor_interpolated = new Microsensor(radius-x_res, x_res, new double[]{(-world_x/2) + x_res + (x_res/2), y_res/2, z_res/2}, Axis.X);
        microsensor_interpolated.setInterpolated(true);
        defineDevice(microsensor_interpolated, "microsensor_interpolated");

        String file_path = "/home/jonny/data/diffusion_verification/d0p5_deg0_x2p5_cubic_oneshot/";

        // EXPORTERS
        defineExporter(new MicrosensorExporter(file_path, "microsensor", "S1", sample_time), "microsensor_data");
        defineExporter(new MicrosensorExporter(file_path, "microsensor_interpolated", "S1", sample_time), "microsensor_interpolated_data");

        Sampler chemical_exporter = new Sampler(file_path, sample_time);
        chemical_exporter.addSample(new TotalChemicalQuantity("S1"));
        defineExporter(chemical_exporter, "chemical_exporter");

        MicrosensorRadialExporter radial = new MicrosensorRadialExporter(file_path, sample_time);
        radial.setDeviceKey("microsensor");
        radial.source_position = source_position;
        radial.chemical_id = "S1";
        radial.resolution = 5;
        radial.interpolated = true;
        defineExporter(radial, "microsensor_radial_data");
    }


    int n = 0;
    public void step(){
        if(n++ == 0) {
            World.getInstance().setExtracellularConcentration("S1", initial_concentration, source_position);
            System.out.println(World.getInstance().getGridCellSize());
        }
        if(World.getInstance().getWorldTime() > 15){
            simulator.getWorld().finishExporters();
            Simbiotics.saveAndExit();
        }
    }
}