# Sheep Herding Behaviour
### Collective Behaviour, Group A, 2026/2027 Winter Semester

* * *

## Team

| Name               | GitHub account                                           |
|--------------------|----------------------------------------------------------|
| *Daurian Garnier*  | [@Daurian-Garnier](https://github.com/daurian-garnier)   |
| *Kenny Weidemann*  | [@jawe456d](https://github.com/jawe456d)                 |

* * *

## Running the Simulation

You can execute the simulation and launch the interactive JavaFX trajectory replay from the project root directory using Maven:

```bash
mvn clean javafx:run
```

Use JDK 17 or newer. The first run writes CSV files to `log/`; when
`logging.compute_video` is enabled, the replay opens after the simulation
finishes. Keep the working directory at the project root so both JSON
configuration files and the generated log paths resolve correctly.

In the replay window, use **Start/Stop** for playback, **Previous/Next** to
step one frame at a time, or drag the timeline slider to seek. Scroll over the
field to zoom around the pointer; panning and pointer-anchored zoom are clamped
to the field's 24-pixel viewport margin. As you zoom out, the view recenters
when the full field fits. While the field is clipped, left-drag to pan. The zoom
increment per wheel event is configured by `window.zoom_factor` (a value
greater than 1) in `graphics_parameters.json`.

* **Configuration:** Simulation parameters (arena geometry, agent counts, behavioral weights, random seeds, and batch logging options) are configured in `parameters.json`. Visualization styles, entity dimensions, trajectory trails (`pencil`), and HUD overlays (`status`) are configured in `graphics_parameters.json`.
* **Outputs:** Time-series metrics (`metrics_<condition>_seed<seed>.csv`) and individual agent trajectories (`trajectories_<condition>_seed<seed>.csv`) are exported to the `log/` directory for quantitative evaluation.
* *Note: While active development is ongoing, certain experimental extensions may still be in progress.*

* * *

## Project Description

This project investigates the collective behavior of domestic sheep (*Ovis aries*) as they dynamically balance conflicting ecological imperatives: spatial dispersion during grazing and rapid cohesive aggregation when evading threats. When undisturbed, individuals disperse into loose subgroups to maximize grazing area; however, when a threat—such as a herding dog—approaches, startle responses trigger a rapid "fast-packing" transition ([Ginelli et al., 2015](https://doi.org/10.1073/pnas.1503749112)) driven by selfish-herd shielding ([Hamilton, 1971](https://doi.org/10.1016/0022-5193(71)90189-5); [King et al., 2012](https://doi.org/10.1016/j.cub.2012.05.008)). During active herding, the flock and the dog exhibit coupled, oscillatory zig-zag trajectories as the dog alternates between driving the flock centroid and collecting separated outliers ([Strömbom et al., 2014](https://doi.org/10.1098/rsif.2014.0719); [Jadhav et al., 2024](https://doi.org/10.1038/s42003-024-07245-8)).

Grounded in these empirical and theoretical studies, our agent-based simulation is implemented in **Java**. Rather than proposing an arbitrary model from scratch, we follow an incremental, hypothesis-driven comparative methodology:
1. **Reproduce the Jadhav et al. (2024) baseline** (coupled sheep–dog escaping and zig-zag herding dynamics) and validate it quantitatively using flock polarization ($P$), cohesion ($C$), elongation ($E$), and dog relative positioning.
2. **Integrate intermittent behavioral phases**—specifically **Grazing** ($q=0$) and **Foraging** ($q=1$) transitions adapted from [Ginelli et al. (2015)](https://doi.org/10.1073/pnas.1503749112) and [Gómez-Nava et al. (2022)](https://doi.org/10.1038/s41567-022-01769-8)—and compare the combined model against the pure evasion baseline (`jadhav_only`).
3. **Introduce individual heterogeneity** (such as age- and fear-modulated perception and locomotion thresholds, grounded in [Dwyer, 2004](https://doi.org/10.1017/S0962728600028384)) alongside physical collision mechanics and 2D agent shapes, evaluating each addition systematically—both individually and in combination—on the core collective metrics.

* * *

## References

1. **Ginelli, Francesco, Fernando Peruani, Marie-Hélène Pillot, Hugues Chaté, Guy Theraulaz, and Richard Bon.** "[Intermittent Collective Dynamics Emerge from Conflicting Imperatives in Sheep Herds](https://doi.org/10.1073/pnas.1503749112)." *Proceedings of the National Academy of Sciences of the United States of America*, vol. 112, no. 41, 2015, pp. 12729–12734.  
   Quantifies how grazing Merino sheep alternate between slow spatial dispersion and sudden, avalanche-like regrouping events without external threats, balancing individual foraging space against cohesive anti-predator protection.

2. **Jadhav, Vivek, Roberto Pasqua, Christophe Zanon, Matthieu Roy, Gilles Tredan, Richard Bon, Vishwesha Guttal, and Guy Theraulaz.** "[Collective Responses of Flocking Sheep (*Ovis aries*) to a Herding Dog (Border Collie)](https://doi.org/10.1038/s42003-024-07245-8)." *Communications Biology*, vol. 7, no. 1, 2024, p. 1543.  
   Uses Ultra-Wideband tracking to analyze how a sheep flock coordinates its escape under active herding, demonstrating front-to-back directional information transfer and coupled zig-zag trajectories replicated by a discrete-time attraction–alignment–repulsion model.

3. **Gómez-Nava, Luis, Richard Bon, and Fernando Peruani.** "[Intermittent Collective Motion in Sheep Results from Alternating the Role of Leader and Follower](https://doi.org/10.1038/s41567-022-01769-8)." *Nature Physics*, vol. 18, no. 12, 2022, pp. 1494–1501.  
   Investigates spontaneous intermittent movement in small sheep flocks, showing how alternation between stationary grazing phases and cohesive collective motion episodes with rotating temporary leaders enables democratic information pooling.

4. **King, Andrew J., Alan M. Wilson, Simon D. Wilshin, John Lowe, Hamed Haddadi, Stephen Hailes, and A. Jennifer Morton.** "[Selfish-Herd Behaviour of Sheep under Threat](https://doi.org/10.1016/j.cub.2012.05.008)." *Current Biology*, vol. 22, no. 14, 2012, pp. R561–R562.  
   Provides empirical GPS tracking evidence supporting Hamilton's selfish-herd theory, showing that sheep approached by a herding dog move strongly toward the geometric centroid of the flock to form a tight protective cluster.

5. **Hamilton, William D.** "[Geometry for the Selfish Herd](https://doi.org/10.1016/0022-5193(71)90189-5)." *Journal of Theoretical Biology*, vol. 31, no. 2, 1971, pp. 295–311.  
   Establishes the theoretical foundation of centripetal aggregation under predation risk, demonstrating how individuals reduce their personal domain of danger by positioning neighbors between themselves and threats.

6. **Dwyer, Cathy M.** "[How Has the Risk of Predation Shaped the Behavioural Responses of Sheep to Fear and Distress?](https://doi.org/10.1017/S0962728600028384)" *Animal Welfare*, vol. 13, no. 3, 2004, pp. 269–281.  
   Reviews how anti-predator responses—such as vigilance, flight initiation distance, and tight flocking—vary across individuals according to age, sex, and prior experience, grounding individual parameter heterogeneity in our model.

7. **Strömbom, Daniel, Richard P. Mann, Alan M. Wilson, Stephen Hailes, A. Jennifer Morton, David J. T. Sumpter, and Andrew J. King.** "[Solving the Shepherding Problem: Heuristics for Herding Autonomous, Interacting Agents](https://doi.org/10.1098/rsif.2014.0719)." *Journal of the Royal Society Interface*, vol. 11, no. 100, 2014, p. 20140719.  
   Formulates the two-state shepherding heuristic (driving the flock's center of mass toward a target vs. collecting separated outliers) that underpins autonomous herding-dog navigation models.

8. **Ortiz-Plata, Carmen, José De Lucas-Tron, and Genaro C. Miranda-de la Lama.** "[Breed Identity and Leadership in a Mixed Flock of Sheep](https://doi.org/10.1016/j.jveb.2011.07.002)." *Journal of Veterinary Behavior*, vol. 7, no. 2, 2012, pp. 94–98.  
   Examines social segregation and movement leadership in mixed-breed flocks, providing context for future extensions on heterogeneous group composition.

* * *

## Goals & Roadmap

1. **Core Java Simulation & Replay Architecture** — *Done*  
   Decoupled physics engine (`Simulation`), JSON parameter management (`Parameters`), batch CSV logging (`metrics` & `trajectories`), and interactive JavaFX trajectory replay (`Graphics` with timeline scrubbing and trail rendering).
2. **Baseline Reproduction (Jadhav et al., 2024)** — *Done*  
   Implementation of the discrete-time vector summation model (`jadhav_only = true`) and the two-state herding dog controller (`Driving` vs. `Collecting`), validated via polarization, cohesion, elongation, and zig-zag trajectory plots.
3. **Combined Behavioral Model (Grazing / Foraging / Escaping)** — *WIP*  
   Integration of **Grazing** ($q=0$) and **Foraging** ($q=1$) state transitions and area-maximization rules alongside **Escaping** ($q=2$), enabling quantitative comparison against the pure Jadhav baseline.
4. **Individual Heterogeneity (Age, Fear & Thresholds)** — *TODO*  
   Introduction of individual biological traits modulating perception radii, sprint speeds, and startle thresholds, evaluated across multi-seed batch runs.
5. **Physical Collision System & 2D Entity Shapes** — *TODO*  
   Addition of rigid-body / steric collision resolution and 2D geometric entity footprints, testing isolated and combined configurations against baseline collective metrics.

* * *

## Milestones

1. **First Report — 13/11/26**  
   *Goal:* Provide an overview of existing literature regarding collective behaviors in sheep flocks and explain our modeling approach.  
   *Links:* [PDF](./Collective_behavior_Seminar_Paper_1.pdf) | [Overleaf](https://www.overleaf.com/project/6ae9ad2bda054dfc3f24fa3d/share#f4f74537224b2ce89bc3a88d6da158175baf27b9137c41c3)

2. **Second Report — 11/12/26**  
   *Goal:* Revise the manuscript following peer feedback using the IMRAD structure. Define clear research questions, mathematical formulations, parameter tables, baseline reproduction of Jadhav et al. (2024), and quantitative validation metrics.
   *Links:* [PDF](./Collective_behaviour_Seminar_Paper_2..pdf) | [Overleaf](https://www.overleaf.com/project/6b0d920c93dffb9e9e825c87)

4. **Final Report — 08/01/27**  
   *Goal:* Complete the 6-page PNAS-formatted scientific report comparing the Jadhav baseline, the combined Grazing/Foraging/Escaping model, individual heterogeneity, and collision/2D-shape extensions across multi-seed experiments.

5. **Final Presentation — 08/01/27**  
   *Goal:* Deliver a 5-minute presentation covering: (a) problem overview and relevance, (b) starting goals and achieved results, (c) main challenges and solutions, and (d) lessons learned.

6. **Presentation Video — 08/01/27**  
   *Goal:* Produce a 3-minute narrated video (MP4, 1280×720 @ 30fps) showcasing simulation runs, baseline reproduction, model extensions, and up to three primary conclusions.

   ## Parameters Reference

All simulation and rendering settings are externalized in two JSON files at the project root so experiments can be reproduced without recompiling.

### 1. Simulation Parameters (`parameters.json`)

#### `simulation`
* `min_seed`: Starting PRNG seed (`43`) for reproducible stochastic runs.
* `dt`: Discrete simulation time step in seconds (`1.0` s, matching Jadhav et al., 2024).
* `max_time_sec`: Maximum simulation duration (`1000` s).
* `field_x`, `field_y`: Arena dimensions in meters (`250.0` × `250.0` m, matching Jadhav et al.'s computational box length $L = 250$ m).
* `n_sheep`: Number of sheep in the flock ($N = 14$).
* `initial_flock_x`, `initial_flock_y`: Initial spawn coordinates of the flock barycenter.
* `initial_flock_radius`: Initial spawn radius of the flock around its center.
* `initial_dog_distance`: Initial distance of the herding dog behind the flock barycenter.
* `delay_dog_apparition`: Delay in seconds before the herding dog appears (`0.0` means immediate appearance).
* `target_x`, `target_y`: Destination coordinates $\vec{r}_T$ toward which the dog drives the flock.

#### `logging` & `modes`
* `n_repetitions`, `n_log_movement`: Number of batch seeds to execute and how many trajectories to log.
* `log_metrics`, `log_interval_steps`, `log_folder`: Enables CSV logging (`metrics_*.csv` and `trajectories_*.csv`) every $k$ steps into `log/`.
* `log_name`: Optional custom name for the metrics and trajectory files (for example, `metrics_experimentA_seed43.csv` and `trajectories_experimentA_seed43.csv`); an empty string keeps the default filenames.
* `compute_video`: Launches the interactive JavaFX replay window after the simulation completes.
* `jadhav_only`: When `true`, disables Grazing/Foraging transitions so all sheep remain in the continuous active herding model of Jadhav et al. (2024).
* `enable_dog`: Enables or disables the herding dog (null model when `false`; the dog cannot be re-enabled from the replay UI in this mode).
* `enable_contagion`: Enables social alarm contagion when a perceived neighbor enters `Escaping` ($q = 2$).
* `can_cross_boundaries`: Allows agents to cross arena borders (`true`) or reflects them at fences (`false`).

#### `sheep`
* `walk_speed` ($v_{\text{walk}}$), `run_speed` ($v_{\text{run}} = v_S$): Locomotion speeds in Foraging (`0.3` m/s) and Escaping (`1.0` m/s, Jadhav et al.).
* `forage_radius`, `perception_radius`: Metric interaction radii for Foraging dispersion and general neighbor perception.
* `repulsion_radius` ($d_{\text{Rep}} = R_a$): Short-range pairwise collision avoidance radius (`2.0` m).
* `dog_detection_radius` ($R_D$): Distance within which a sheep detects and flees from the dog (`12.0` m).
* `jadhav_k_nearest` ($K_{\text{atr}}$): Number of topologically nearest neighbors considered (`10`).
* `jadhav_n_att` ($n_{\text{Att}}$): Number of neighbors randomly sampled from $K_{\text{atr}}$ for attraction (`4` in Jadhav et al.'s simulation code; `5` in paper text).
* `jadhav_n_ali` ($n_{\text{Ali}}$): Number of neighbors randomly sampled from the chosen $n_{\text{Att}}$ set for alignment (`1`).
* `w_inertia` ($\alpha$), `w_att` ($w_{\text{Att}}$), `w_ali` ($w_{\text{Ali}}$), `w_rep` ($w_{\text{Rep}}$), `w_dog` ($w_{\text{Dog}}$), `w_noise` ($\epsilon$): Relative weights of inertial persistence (`0.5`), attraction (`1.5`), alignment (`1.3`), sheep repulsion (`2.0`), dog repulsion (`1.0`), and isotropic angular noise (`0.3` in Jadhav et al.'s code / `0.5` in text).
* `w_wall`: Boundary repulsion weight when `can_cross_boundaries` is `false`.
* `p_grazing_to_foraging` ($p_{01}$), `p_foraging_to_grazing` ($p_{10}$): Spontaneous transition rates ($\text{s}^{-1}$) between Grazing ($q=0$) and Foraging ($q=1$) in the combined model.

#### `dog`
* `speed` ($v_D$), `slow_speed` ($v_{\text{slow}}$): Normal dog speed (`1.5` m/s) and reduced speed (`0.05` m/s) when within $l_a$ of any sheep.
* `l_sep`: Dispersion threshold triggering `Collecting` ($q=1$) when $\max_i \|\vec{r}_i - \vec{r}_B\| > l_{\text{sep}}$ (Jadhav et al. default: $R_a N^{2/3} \approx 11.62$ m). Like the three next variables, definition may be omitted to use the original formula instead.
* `l_drive`: Driving offset behind the flock barycenter along the target axis ($R_a \sqrt{N} \approx 7.48$ m).
* `l_collect`: Collecting offset behind the farthest stray sheep $i^*$ ($R_a = 2.0$ m).
* `l_a`: Slowdown distance threshold around any sheep ($R_a = 2.0$ m).
* `lock_stray_target`, `release_threshold_ratio`: Optional extension toggle (default `false` for exact Jadhav behavior) that locks onto a stray sheep until its distance to $\vec{r}_B$ drops below `release_threshold_ratio * l_sep`.

---

### 2. Graphics & Replay Parameters (`graphics_parameters.json`)

* `window`: Viewport dimensions, frame rate / playback speed, background color, and pointer-anchored zoom increment (`zoom_factor > 1`).
* `field`: Arena border rendering, target marker display, and viewport margin (`24` px).
* `sheep` & `dog`: Entity visual sizes, shapes, heading indicators, and state-based color palettes (`Grazing`, `Foraging`, `Escaping`, `Driving`, `Collecting`).
* `pencil`: Trajectory trail rendering settings (trail length, stroke width, optional multicolor HSV palette per sheep, and black dog trail).
* `status`: On-screen HUD overlay toggles displaying live step, time, state counts, and collective metrics ($C$, $P$, $E$).

---

## Baseline Calibration & Zig-Zag Emergence

When running the exact default parameters from Jadhav et al. (2024)—specifically `w_noise = 0.3` (from their MATLAB script `simulation_hm.m`; `0.5` in the manuscript text) and `l_sep = 11.62` m ($R_a N^{2/3}$)—the simulated flock stays so tightly packed ($\max_i \|\vec{r}_i - \vec{r}_B\| < 11.62$ m) that the dog remains permanently in the `Driving` state ($q = 0$) and pushes the herd in a straight line toward the target without lateral zig-zagging.

In Jadhav et al.'s computational model, zig-zag trajectories emerge only when angular perturbations push peripheral sheep beyond $l_{\text{sep}}$, forcing the dog to alternate between `Driving` ($q = 0$) behind the barycenter and `Collecting` ($q = 1$) on alternating flanks. Increasing the angular noise weight to `w_noise = 1.5` (vs. `0.3` / `0.5` in the original paper) and tightening the dispersion threshold to `l_sep = 5.0` m (vs. `11.62` m in the original paper) triggers regular `Driving` $\leftrightarrow$ `Collecting` transitions and reproduces the characteristic coupled zig-zag trajectories of the dog and flock.
