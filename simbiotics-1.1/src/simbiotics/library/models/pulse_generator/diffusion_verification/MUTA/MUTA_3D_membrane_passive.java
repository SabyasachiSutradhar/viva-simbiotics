package simbiotics.library.models.pulse_generator.diffusion_verification.MUTA;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.devices.chemicals.qChemicalFieldCapturer;
import simbiotics.library.devices.chemicals.qChemicalFieldCapturerExporter;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.exporters.chemicals.MicrosensorRadialExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 17/01/17.
 */
public class MUTA_3D_membrane_passive extends Model {
    public static void main(String[] args){
        initialise(MUTA_3D_membrane_passive.class);
    }

    String file_path = "/home/jonny/project/biofilm/results/MUTA/3D/membrane_passive/";
    double sample_time = 0.01;
    double end_time = 10;

    double world_size = 100;
    double voxel_max_size = 10;
    double time_step = 0.01;

    double diffusion_rate = 10;
    double degradation_rate = 0.0;

    double initial_concentration = 100;

    double[] source_position = {0.0, 0.0, 0.0};

    double radial_resolution = 5;
    boolean radial_interploted = false;


    public void build(){

        // define domain and physical laws
        defineWorldSize(world_size);
        definePhysics(new StandardPhysics());
        defineConstant("TIME_STEP", time_step);

        // define diffusion laws and chemical species
        defineDiffusion(new StandardDiffusion(world_size, voxel_max_size));
        defineChemicalSpecies(new Chemical("S1", diffusion_rate, degradation_rate));

        // define chemical source
        defineInitialChemicalConcentration(new Pair("S1", initial_concentration));

        // define cell with permeable membrane
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("S1", "passive", 0.01);
        defineCellBehaviour(membrane, "membrane");
        defineCellSpecies(new CellSpecies("membrane_species",  Color.RED, new Sphere(1.0), "membrane"));

        defineCellAtPosition("membrane_species", new double[]{0.0, 0.0, 0.0}, "my_cell");

        // define analysis equipment
        Sampler sampler = new Sampler(file_path, sample_time);
        sampler.addSample(new TotalChemicalQuantity("S1"));
        defineExporter(sampler, "total_S1");

        Sampler sampler2 = new Sampler(file_path, sample_time);
        sampler2.addSample(new WorldTime(), "world_time");
        sampler2.addSample(new CellChemicalQuantity("S1"), "S1_quantity");
        sampler2.addSample(new CellChemicalConcentration("S1"), "S1_concentration");
        defineExporter(sampler2, "intracellular");


        defineDevice(new Microsensor(world_size / 2, voxel_max_size, new double[]{0, 0, 0}, Axis.X, Axis.Y, Axis.Z), "microsensor");
        defineExporter(new MicrosensorExporter(file_path, "microsensor", "S1", sample_time), "microsensor_data");

        MicrosensorRadialExporter radial = new MicrosensorRadialExporter(file_path, sample_time);
        radial.setDeviceKey("microsensor");
        radial.source_position = source_position;
        radial.chemical_id = "S1";
        radial.resolution = radial_resolution;
        radial.interpolated = radial_interploted;
        defineExporter(radial, "microsensor_radial_data");

        defineDevice(new qChemicalFieldCapturer(Axis.Y), "capturer");
        defineExporter(new qChemicalFieldCapturerExporter(file_path, sample_time, "capturer"), "capturer_data");

        defineSchedule(new ExportPeriodically(0.01), "exporter");
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }

}