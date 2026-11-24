/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.devices.video;


import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.visualisation.ui.GUIManager;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Device;
import simbiotics.visualisation.graphics.render.GUIFrame;
import cx3dp.simulation.SimulationState;
import cx3dp.utilities.video.AVIOutputStream.VideoFormat;
import simbiotics.core.engine.Constants;

public class Camera extends Device {

	VideoRecorder recorder;
	boolean started = false;
	boolean stopped = false;
	public boolean run_automatically = true;
	public String frame_id;

    /** Options **/
    private VideoFormat format = VideoFormat.JPG;
	private float quality = 1f;
	public String file = "my_simbiotics/videos/video.avi";
    public int
		frame_rate = 30,
		frame_interval = 50,
		time_scale = 1,
		start_time = 0,
		stop_time = 0;
	public double time_step;

	/** Constructor **/
	public Camera(){
		super("camera");
	}
	public Camera(String file){
		this();
		this.file = file;
	}
	public Camera(String file, int frame_interval){
		this();
		this.file = file;
		this.frame_interval = frame_interval;
	}
	public Camera(String file, int start_time, int stop_time, int frame_interval){
		this();
		this.file = file;
		this.start_time = start_time < 1 ? 1 : start_time;
		this.stop_time = stop_time <= start_time ? 0 : stop_time;
		this.frame_interval = frame_interval;
		this.frame_rate = 30;
		this.time_scale = 1;
		this.quality = 1f;
		this.format = VideoFormat.JPG;
	}
	public Camera getCopy(){
		Camera new_camera = new Camera();
		new_camera.file = file;
		new_camera.start_time = start_time;
		new_camera.stop_time = stop_time;
		new_camera.frame_interval = frame_interval;
		new_camera.frame_rate = frame_rate;
		new_camera.time_scale = time_scale;
		new_camera.quality = quality;
		new_camera.format = format;
		return new_camera;
	}

	/** Run the video recorder **/
	public void run(){
		if(stopped)
			return;

		// get the current simulation cycle
		int time = (int)((1/time_step) * (SimulationState.getLocal().cycle_counter - 1));

		if(time == start_time && run_automatically)
			start();

		if(stop_time != 0)
			if(time == stop_time)
				stop();

		if(time % frame_interval != 0)
			return;

		if(!started)
			return;

		// if the current cycle is not between the start and stop cycle times, then exit the function
		if(start_time != 0)
			if(time < start_time)
				return;

		if(stop_time != 0)
			if(time >= stop_time)
				return;

		recorder.paint(frame_id == null ? GUIFrame.getCurrent() : GUIManager.getInstance().getFrame(frame_id));
	}

	public void init(Model model){
		super.init(model);
		this.time_step = Constants.get("TIME_STEP");
	}

	/** Start recording **/
	public void start(){
		if(!SimbioticsConfig.gui){
			System.out.println("Camera.start() Error! Camera can not record [ " + file + " ] as no GUI for simulation");
			return;
		}
		if(frame_id != null){
			System.out.println("Camera starting recording [ " + file + " ] for frame [ " + frame_id + " ]");
			recorder = new VideoRecorder(file, frame_id);
		}else{
			System.out.println("Camera starting recording [ " + file + " ]");
			recorder = new VideoRecorder(file);
		}
		recorder.setFrameRate(frame_rate);
		recorder.setTimeScale(time_scale);
		recorder.setQuality(quality);
		recorder.setFormat(format);
		recorder.start();
		started = true;
	}

	/** Stop recording **/
	public void stop(){
		if(stopped)
			return;
		stopped = true;
		if(recorder != null)
			recorder.stop();
	}

	public void setFrameId(String frame_id){
		this.frame_id = frame_id;
	}

	/** Getters and setters **/
	public float getQuality() {
		return quality;
	}
	public void setQuality(float quality) {
		this.quality = quality;
	}
	public void setFile(String file) {
		this.file = file;
	}
	public String getFile() {
		return file;
	}
	public void setFrameRate(int frameRate) {
		this.frame_rate = frameRate;
	}
	public int getFrameRate() {
		return frame_rate;
	}
	public void setTimeScale(int time_scale) {
		this.time_scale = time_scale;
	}
	public int getTimeScale() {
		return time_scale;
	}
}
