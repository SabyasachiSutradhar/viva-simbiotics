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
public class DIFFUSION_test3 extends Model {
    public static void main(String[] args){
        initialise(DIFFUSION_test3.class);
    }

    double world_x = 100;
    double world_y = 100;
    double world_z = 100;

    int depth = 5;
    double sample_time = 1.0;

    double radius = 4;
    double resolution = 0.25;

    boolean parallel = false;
    double time_step = 0.01;
    double diffusion_constant = 10;
    double degradation_constant = 0.000;
    double flux_rate = 0.01;

    double x_res = world_x / (Math.pow(2, depth));
    double y_res = world_y / (Math.pow(2, depth));
    double z_res = world_z / (Math.pow(2, depth));

    public void build(){

        // CONSTANTS and CONFIG
        Constants.defineConstant("TIME_STEP", time_step);
        SimbioticsConfig.parallel = parallel;

        // ENVIRONMENT
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new EfficientDiffusion(depth));

        // CHEMICALS
        defineChemicalSpecies(new Chemical("S1", diffusion_constant, degradation_constant));
        defineChemicalInterface(new ChemicalSource(new double[]{0, 0, 0}, new ChemicalFlux("S1", flux_rate)), "S1_source");

        // DEVICES
        defineDevice(new Microsensor(radius, resolution, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z), "microsensor");

        // EXPORTERS
        defineExporter(new MicrosensorExporter("/home/jonny/", "microsensor", "S1", sample_time), "microsensor_data");
    }
}
