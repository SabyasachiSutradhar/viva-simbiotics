/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.devices.video;


import cx3dp.utilities.video.AVIOutputStream.VideoFormat;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.visualisation.graphics.render.GUIFrame;

public class CameraAnimated {

	VideoRecorder recorder;
	boolean started = false;
	boolean stopped = false;
	public boolean run_automatically = true;
	public String frame_id;
	public GUIFrame frame = null;

    /** Options **/
    private VideoFormat format;
    private float quality;
    private String file;
    private int
		frame_rate,
		frame_interval,
		time_scale,
		start_cycle,
		stop_cycle;

	/** Constructor **/
	public CameraAnimated(String file){
		this(file, 0, 0, 100);
	}
	public CameraAnimated(String file, int frame_interval){
		this(file, 0, 0, frame_interval);
	}
	public CameraAnimated(String file, int start_cycle, int stop_cycle, int frame_interval){
		this.file = file;
		this.start_cycle = start_cycle < 1 ? 1 : start_cycle;
		this.stop_cycle = stop_cycle <= start_cycle ? 0 : stop_cycle;
		this.frame_interval = frame_interval;
		this.frame_rate = 30;
		this.time_scale = 1;
		this.quality = 1f;
		this.format = VideoFormat.JPG;
	}

	/** Run the video recorder **/
	public void run(){
		recorder.paint(frame);
	}

	/** Start recording **/
	public void start(){
		if(!SimbioticsConfig.gui){
			System.out.println("Camera.start() Error! Camera can not record [ " + file + " ] as no GUI for simulation");
			return;
		}
		System.out.println("Camera starting recording [ " + file + " ] ");
		recorder = new VideoRecorder(file);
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
		recorder.stop();
	}

	public void setFrameId(String frame_id){
		this.frame_id = frame_id;
	}

	public void setFrame(GUIFrame frame){
		this.frame = frame;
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
