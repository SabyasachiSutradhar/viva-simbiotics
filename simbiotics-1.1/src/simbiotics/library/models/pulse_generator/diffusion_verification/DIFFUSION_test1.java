package simbiotics.library.models.pulse_generator.diffusion_verification;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.EfficientDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;

/**
 * Created by jonny on 17/01/17.
 */
public class DIFFUSION_test1 extends Model {
    public static void main(String[] args){
        initialise(DIFFUSION_test1.class);
    }

    double world_x = 20;
    double world_y = 10;
    double world_z = 20;
    double offset = 0.000001;

    int depth = 5;
    double sample_time = 1.0;

    boolean parallel = false;
    double time_step = 0.01;
    double diffusion_constant = 0.0001;
    double degradation_constant = 0.001;
    double flux_rate = 0.001;

    double x_res = world_x / (Math.pow(2, depth));
    double y_res = world_y / (Math.pow(2, depth));
    double z_res = world_z / (Math.pow(2, depth));

    public void build(){

        // CONSTANTS and CONFIG
        Constants.defineConstant("TIME_STEP", time_step);
        SimbioticsConfig.parallel = parallel;
        SimbioticsConfig.results_dir = "results/diffusion/ancient";

        // ENVIRONMENT
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new EfficientDiffusion(depth));

        // CHEMICALS
        defineChemicalSpecies(new Chemical("S1", diffusion_constant, degradation_constant));
        defineChemicalInterface(new ChemicalSource(new double[]{x_res, y_res, z_res}, new ChemicalFlux("S1", flux_rate)), "S1_source");

        // DEVICES
        defineDevice(new Microsensor((world_x - (2*offset)), x_res, new double[]{(-world_x/2)+offset, 0, 0}, Axis.X), "microsensor_x");
        defineDevice(new Microsensor((world_y - (2*offset)), y_res, new double[]{0, (-world_y/2)+offset, 0}, Axis.Y), "microsensor_y");
        defineDevice(new Microsensor((world_z - (2*offset)), z_res, new double[]{0, 0, (-world_z/2)+offset}, Axis.Z), "microsensor_z");

        // EXPORTERS
        defineExporter(new MicrosensorExporter("microsensor_x", "S1", sample_time), "microsensor_x_data");
        defineExporter(new MicrosensorExporter("microsensor_y", "S1", sample_time), "microsensor_y_data");
        defineExporter(new MicrosensorExporter("microsensor_z", "S1", sample_time), "microsensor_z_data");
    }
}
