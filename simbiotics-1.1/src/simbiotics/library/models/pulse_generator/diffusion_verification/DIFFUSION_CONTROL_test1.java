package simbiotics.library.models.pulse_generator.diffusion_verification;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.exporters.chemicals.MicrosensorRadialExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;

/**
 * Created by jonny on 17/01/17.
 */
public class DIFFUSION_CONTROL_test1 extends Model {
    public static void main(String[] args){
        initialise(DIFFUSION_CONTROL_test1.class);
    }

    double resolution = 0.25;

    double world_x = 100;
    double world_y = 100;
    double world_z = 100;

    String file_path = "/home/jonny/desktop/verification/diffusion/";

    double time_step = 0.01;
    double duration = 21;
    double sample_time = 0.25;
    double x = 2;
    double diffusion_constant = 10;
    double degradation_constant = 0;

    int depth = 4;// Maths.log2((int) (world_x / 2));

    double offset = 0.0001;

    double radius = (world_x/2) - (2*offset);
    boolean parallel = true;
    double flux_rate = 2000;

    double x_res = world_x / (Math.pow(2, depth));
    double y_res = world_y / (Math.pow(2, depth));
    double z_res = world_z / (Math.pow(2, depth));

    double[] source_position = new double[]{x_res / 2, y_res / 2, z_res / 2};
    double initial_concentration = 100;

    public void build(){

        System.out.println("DEPTH: " + depth);
        System.out.println("RESOLUTION: " + x_res);
        // CONSTANTS and CONFIG
        Constants.defineConstant("TIME_STEP", time_step);
        SimbioticsConfig.parallel = parallel;
        SimbioticsConfig.results_dir = "/home/jonny/desktop/verification/diffusion/";

        // ENVIRONMENT
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(depth));

        // CHEMICALS
        defineChemicalSpecies(new Chemical("S1", diffusion_constant, degradation_constant));
        defineChemicalInterface(new ChemicalSource(new double[]{0, 0, 0}, new ChemicalFlux("S1", flux_rate)), "S1_source");

        // DATA COLLECTION 1
        defineDevice(new Microsensor((world_x - (2*offset)), x_res, new double[]{(-world_x/2)+offset, 0, 0}, Axis.X), "microsensor_x");
        defineDevice(new Microsensor((world_y - (2*offset)), y_res, new double[]{0, (-world_y/2)+offset, 0}, Axis.Y), "microsensor_y");
        defineDevice(new Microsensor((world_z - (2*offset)), z_res, new double[]{0, 0, (-world_z/2)+offset}, Axis.Z), "microsensor_z");
        defineExporter(new MicrosensorExporter("microsensor_x", "S1", sample_time), "microsensor_x_data");
        defineExporter(new MicrosensorExporter("microsensor_y", "S1", sample_time), "microsensor_y_data");
        defineExporter(new MicrosensorExporter("microsensor_z", "S1", sample_time), "microsensor_z_data");

        // DATA COLLECTION 2
        Microsensor microsensor_interpolated = new Microsensor(radius, x_res, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z);
        microsensor_interpolated.setInterpolated(true);
        defineDevice(microsensor_interpolated, "microsensor_interpolated");
        defineExporter(new MicrosensorExporter("microsensor_interpolated", "S1", sample_time), "microsensor_interpolated_data");

        // DATA COLLECTION 3
        Microsensor microsensor_interpolated_symmetric = new Microsensor(radius, x_res, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z);
        microsensor_interpolated_symmetric.setInterpolated(true);
        microsensor_interpolated_symmetric.setScanSymmetric(true);
        defineDevice(microsensor_interpolated_symmetric, "microsensor_symmetric_interpolated");
        defineExporter(new MicrosensorExporter("microsensor_symmetric_interpolated", "S1", sample_time), "microsensor_interpolated_symmetric_data");

        // DATA COLLECTION 4
        Microsensor microsensor_symmetric = new Microsensor(radius, x_res, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z);
        microsensor_symmetric.setScanSymmetric(true);
        defineDevice(microsensor_symmetric, "microsensor_symmetric");
        defineExporter(new MicrosensorExporter("microsensor_symmetric", "S1", sample_time), "microsensor_symmetric_data");

        // DATA COLLECTION 5
        Sampler chemical_exporter = new Sampler(sample_time);
        chemical_exporter.addSample(new TotalChemicalQuantity("S1"));
        chemical_exporter.addSample(new TotalExtracellularChemicalQuantity("S1"));
        defineExporter(chemical_exporter, "chemical_exporter");

        // DATA COLLECTION 6
        MicrosensorRadialExporter radial = new MicrosensorRadialExporter(sample_time);
        radial.setDeviceKey("microsensor_x");
        radial.source_position = source_position;
        radial.chemical_id = "S1";
        radial.resolution = 10;
        radial.interpolated = false;
        defineExporter(radial, "microsensor_radial_data");

        MicrosensorRadialExporter radial_interpolated = new MicrosensorRadialExporter(sample_time);
        radial_interpolated.setDeviceKey("microsensor_x");
        radial_interpolated.source_position = source_position;
        radial_interpolated.chemical_id = "S1";
        radial_interpolated.resolution = 5;
        radial_interpolated.interpolated = true;
        defineExporter(radial_interpolated, "microsensor_radial_interpolated_data");
    }
}
