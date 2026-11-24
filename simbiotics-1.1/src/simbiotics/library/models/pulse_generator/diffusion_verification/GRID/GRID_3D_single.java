package simbiotics.library.models.pulse_generator.diffusion_verification.GRID;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.devices.chemicals.*;
import simbiotics.library.devices.chemicals.grid_samples.GridActiveBiomass;
import simbiotics.library.devices.chemicals.grid_samples.GridExtracellularConcentrationOld;
import simbiotics.library.devices.chemicals.grid_samples.GridTotalCellChemicalQuantity;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 17/01/17.
 */
public class GRID_3D_single extends Model {
    public static void main(String[] args){
        initialise(GRID_3D_single.class);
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
        defineChemicalSpecies(new Chemical("S2", diffusion_rate, degradation_rate));

        // define chemical source
        defineInitialChemicalConcentration(new Pair("S1", initial_concentration));
        defineInitialChemicalConcentration(new Pair("S2", initial_concentration));

        // define cell with permeable membrane
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("S1", "passive", 0.01);
        defineCellBehaviour(membrane, "membrane");
        defineCellSpecies(new CellSpecies("membrane_species", Color.RED, new Sphere(1.0), "membrane"));

        defineCellAtPosition("membrane_species", new double[]{0.0, 0.0, 0.0}, "my_cell");

        // define analysis equipment
        iGridSample sample1 = new GridExtracellularConcentrationOld("S1");
        qGridCapturer grid_sampler = new qGridCapturer();
        grid_sampler.setSampleProtocol(sample1);
        defineDevice(grid_sampler, "grid_sampler");
        qGridCapturerExporter exporter = new qGridCapturerExporter(file_path, 1.0, "grid_sampler");
        exporter.setSampleProtocol(sample1);
        defineExporter(exporter, "grid_sampler_exporter");

        iGridSample sample2 = new GridTotalCellChemicalQuantity("S1");
        qGridCapturer grid_cell_sampler = new qGridCapturer();
        grid_cell_sampler.setSampleProtocol(sample2);
        defineDevice(grid_cell_sampler, "grid_cell_sampler");
        qGridCapturerExporter exporter2 = new qGridCapturerExporter(file_path, 1.0, "grid_cell_sampler");
        exporter2.setSampleProtocol(sample2);
        defineExporter(exporter2, "grid_cell_sampler_exporter");

        qGridCapturer grid_biomass_cell_sampler = new qGridCapturer();
        iGridSample sample3 = new GridActiveBiomass();
        grid_biomass_cell_sampler.setSampleProtocol(sample3);
        defineDevice(grid_biomass_cell_sampler , "grid_biomass_sampler");
        qGridCapturerExporter exporter3 = new qGridCapturerExporter(file_path, 1.0, "grid_biomass_sampler");
        exporter3.setSampleProtocol(sample3);
        defineExporter(exporter3, "grid_biomass_exporter");

        defineSchedule(new ExportPeriodically(0.01, true), "exporter");
    }

    public void prestep(){
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }

}