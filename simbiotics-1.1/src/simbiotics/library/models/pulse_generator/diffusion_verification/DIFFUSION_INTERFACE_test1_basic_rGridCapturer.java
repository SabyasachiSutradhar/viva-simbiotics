package simbiotics.library.models.pulse_generator.diffusion_verification;

import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.*;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.devices.chemicals.grid_samples.rGridExtracellularConcentration;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.EfficientDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;

import java.util.ArrayList;

/**
 * Created by jonny on 17/01/17.
 */
public class DIFFUSION_INTERFACE_test1_basic_rGridCapturer extends Model {
    public static void main(String[] args){
        initialise(DIFFUSION_INTERFACE_test1_basic_rGridCapturer.class);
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
        ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
        fluxes.add(new ChemicalFlux("S1", 0.01));
        defineDevice(new Chemostat(fluxes, new EnvironmentInterface(Axis.Y, AxisFace.MIN)), "chemostat");

        String file_path = "/home/jonny/data/diffusion_verification/d0p5_deg0_x2p5_cubic_oneshot/";

        // EXPORTERS

        defineDevice(new qChemicalFieldImager(new Pair(Axis.Y, -49.5)), "imager");
        defineExporter(new qChemicalFieldImagerExporter(file_path, sample_time, "imager"), "plane_data");

        qChemicalFieldCapturer capturer = new qChemicalFieldCapturer(new Pair(Axis.Y, -49.5));
        capturer.setFrameAxis(Axis.Z);
        defineDevice(capturer, "capturer");
        defineExporter(new qChemicalFieldCapturerExporter(file_path, sample_time, "capturer"), "capturer_data");


        qChemicalFieldCapturer capturer2 = new qChemicalFieldCapturer(new Pair(Axis.Z, -49.5));
        capturer2.setFrameAxis(Axis.Z);
        defineDevice(capturer2, "capturer2");
        defineExporter(new qChemicalFieldCapturerExporter(file_path, sample_time, "capturer2"), "capturer_Z_data");


        defineDevice(new qChemicalFieldImager(), "imager_full");
        defineExporter(new qChemicalFieldImagerExporter(file_path, sample_time, "imager_full"), "plane_full_data");

        defineDevice(new qChemicalFieldCapturer(), "capturer_full");
        defineExporter(new qChemicalFieldCapturerExporter(file_path, sample_time, "capturer_full"), "capturer_full_data");


        qChemicalFieldCapturer capturer1 = new qChemicalFieldCapturer();
        capturer1.setFrameAxis(Axis.Y);
        defineDevice(capturer1, "capturer_full_zslice");

        defineExporter(new qChemicalFieldCapturerExporter(file_path, sample_time, "capturer_full_zslice"), "capturer_full_zslice_data");

        rGridCapturerExporter e1 = new rGridCapturerExporter(file_path, 1.0);
        iGridSample s1 = new rGridExtracellularConcentration("S!");
        e1.setFrameAxis(Axis.Y);
        e1.setSampleProtocol(s1);
        defineExporter(e1, "S1");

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