# Original data from Jadhav et al. (2024) can be found in original_data/.
# In this script, we distinguish between the following data sources:
#   - Terrain: empirical UWB data from Jadhav et al. (drives_data.mat, active driving phases only)
#   - Jadhav: Jadhav et al. MATLAB/Octave simulation data (hm_n_14.mat)
#   - Java Jadhav variants (seeds 42..46):
#       * log/metrics_paper_2_dog_seed4*.csv
#       * log/metrics_paper_2_dog_delay_300_seed4*.csv
#       * log/metrics_paper_2_no_dog_seed4*.csv
#   - Java + Ginelli variants (seeds 42..46):
#       * log/metrics_paper_2_dog_ginelli_seed4*.csv
#       * log/metrics_paper_2_dog_delay_300_ginelli_seed4*.csv
#       * log/metrics_paper_2_ginelli_no_dog_seed4*.csv

import glob
import os
import numpy as np
import pandas as pd
import scipy.io as sio
import matplotlib.pyplot as plt
from matplotlib.colors import LinearSegmentedColormap

# ==============================================================================
# GLOBAL CONFIGURATION
# ==============================================================================
OUTPUT_DIR = "figures"
DEFAULT_FORMATS = ("pdf", "png")

DATA_PATHS = {
    "terrain": "original_data/drives_data.mat",
    "jadhav": "original_data/hm_n_14.mat",
    # Jadhav model in Java (seed-free prefixes -> auto-loads *_seed4*.csv)
    "java_jadhav_dog": "log/metrics_paper_2_dog",
    "java_jadhav_delay": "log/metrics_paper_2_dog_delay_300",
    "java_jadhav_no_dog": "log/metrics_paper_2_no_dog",
    # Combined Ginelli model in Java (seed-free prefixes -> auto-loads *_seed4*.csv)
    "java_ginelli_dog": "log/metrics_paper_2_dog_ginelli",
    "java_ginelli_delay": "log/metrics_paper_2_dog_delay_300_ginelli",
    "java_ginelli_no_dog": "log/metrics_paper_2_ginelli_no_dog",
}

COMMON_COLS = [
    "bary_speed",
    "polarization",
    "cohesion",
    "elongation",
    "dist_dog_last_sheep",
    "dist_dog_barycenter",
    "dog_lateral",
    "angle_diff_rad",
]


def _resolve_path(rel_path):
    """Resolves a relative file path whether executed from project root or python/ subfolder."""
    if os.path.exists(rel_path):
        return rel_path
    parent_rel = os.path.join("..", rel_path)
    if os.path.exists(parent_rel):
        return parent_rel
    return None


def _resolve_java_seed_files(root_or_paths, seed_glob="*4*.csv"):
    """
    Given a seed-free root prefix (e.g. 'log/metrics_paper_2_dog') or explicit path(s),
    finds all matching CSV files with seeds 40..49 (42..46), falling back to *_seed*.csv.
    """
    candidates = [root_or_paths] if isinstance(root_or_paths, str) else list(root_or_paths)
    found = []

    for item in candidates:
        if item.endswith(".csv"):
            resolved = _resolve_path(item)
            if resolved:
                found.append(resolved)
            continue

        for base in (item, os.path.join("..", item)):
            matches = sorted(glob.glob(f"{base}_seed{seed_glob}"))
            if not matches:
                matches = sorted(glob.glob(f"{base}_seed*.csv"))
            found.extend(matches)

    return list(dict.fromkeys(found))


# ==============================================================================
# FIGURE SAVING UTILITY
# ==============================================================================
def save_figure(fig, output_name, output_dir=OUTPUT_DIR, formats=DEFAULT_FORMATS):
    """
    Saves a Matplotlib figure into `output_dir` under `output_name`
    for every extension listed in `formats` (default: ('pdf', 'png')).
    """
    os.makedirs(output_dir, exist_ok=True)
    for ext in formats:
        clean_ext = ext.lstrip(".")
        filepath = os.path.join(output_dir, f"{output_name}.{clean_ext}")
        fig.savefig(filepath, dpi=300, bbox_inches="tight")
        print(f"Saved figure: {filepath}")
    plt.close(fig)


# ==============================================================================
# 1. TRAJECTORY TO COMMON SCHEMA CONVERSION
# ==============================================================================
def trajectories_to_common_df(pos_sheep, pos_dog=None, vel_sheep=None, vel_dog=None, dt=1.0):
    """
    Converts a single trial's trajectories (pos_sheep: (N_sheep, 2, T), pos_dog: (2, T) or None)
    into a standardized DataFrame with COMMON_COLS. Works both with and without a dog.
    """
    if vel_sheep is None:
        vel_sheep = np.gradient(pos_sheep, dt, axis=2)

    n_sheep, _, n_steps = pos_sheep.shape

    bary_pos = np.mean(pos_sheep, axis=0)
    bary_vel = np.mean(vel_sheep, axis=0)
    bary_speed = np.linalg.norm(bary_vel, axis=0)

    sheep_speeds = np.linalg.norm(vel_sheep, axis=1)
    unit_vel = np.zeros_like(vel_sheep)
    moving = sheep_speeds > 1e-8
    unit_vel[:, 0, :][moving] = vel_sheep[:, 0, :][moving] / sheep_speeds[moving]
    unit_vel[:, 1, :][moving] = vel_sheep[:, 1, :][moving] / sheep_speeds[moving]

    sum_dir = np.sum(unit_vel, axis=0)
    polarization = np.linalg.norm(sum_dir, axis=0) / max(1, n_sheep)

    rel_sheep = pos_sheep - bary_pos[None, :, :]
    cohesion = np.mean(np.linalg.norm(rel_sheep, axis=1), axis=0)

    u_long = np.zeros((2, n_steps))
    norm_sum = np.linalg.norm(sum_dir, axis=0)
    valid_dir = norm_sum > 1e-8
    u_long[:, valid_dir] = sum_dir[:, valid_dir] / norm_sum[valid_dir]
    u_long[:, ~valid_dir] = np.array([[1.0], [0.0]])
    u_lat = np.vstack([-u_long[1, :], u_long[0, :]])

    proj_long = np.sum(rel_sheep * u_long[None, :, :], axis=1)
    proj_lat = np.sum(rel_sheep * u_lat[None, :, :], axis=1)
    span_long = np.ptp(proj_long, axis=0)
    span_lat = np.ptp(proj_lat, axis=0)
    denom = span_long + span_lat
    elongation = np.where(denom > 1e-8, (span_long - span_lat) / denom, 0.0)

    if pos_dog is not None:
        if vel_dog is None:
            vel_dog = np.gradient(pos_dog, dt, axis=1)

        rel_dog = pos_dog - bary_pos
        dist_dog_barycenter = np.linalg.norm(rel_dog, axis=0)
        dog_lateral = np.sum(rel_dog * u_lat, axis=0)

        last_sheep_idx = np.argmin(proj_long, axis=0)
        t_idx = np.arange(n_steps)
        last_sheep_pos = pos_sheep[last_sheep_idx, :, t_idx].T
        dist_dog_last_sheep = np.linalg.norm(pos_dog - last_sheep_pos, axis=0)

        phi_dog = np.arctan2(vel_dog[1, :], vel_dog[0, :])
        phi_bary = np.arctan2(bary_vel[1, :], bary_vel[0, :])
        angle_diff_rad = np.arctan2(np.sin(phi_dog - phi_bary), np.cos(phi_dog - phi_bary))
    else:
        dist_dog_barycenter = np.full(n_steps, np.nan)
        dog_lateral = np.full(n_steps, np.nan)
        dist_dog_last_sheep = np.full(n_steps, np.nan)
        angle_diff_rad = np.full(n_steps, np.nan)

    return pd.DataFrame({
        "bary_speed": bary_speed,
        "polarization": polarization,
        "cohesion": cohesion,
        "elongation": elongation,
        "dist_dog_last_sheep": dist_dog_last_sheep,
        "dist_dog_barycenter": dist_dog_barycenter,
        "dog_lateral": dog_lateral,
        "angle_diff_rad": angle_diff_rad,
    })


# ==============================================================================
# 2. DATA LOADERS FOR EACH SOURCE -> COMMON FORMAT
# ==============================================================================
def _parse_octave_text_mat(filepath):
    """Parses Octave ASCII/text .mat files (# Created by Octave ...)."""
    data = {}
    with open(filepath, "r", encoding="utf-8", errors="replace") as f:
        lines = [line.strip() for line in f]

    i = 0
    n = len(lines)
    while i < n:
        line = lines[i]
        if line.startswith("# name:"):
            name = line.split(":", 1)[1].strip()
            i += 1
            var_type = ""
            rows, cols = None, None
            dims = None

            while i < n and lines[i].startswith("#"):
                hdr = lines[i]
                if hdr.startswith("# type:"):
                    var_type = hdr.split(":", 1)[1].strip()
                elif hdr.startswith("# rows:"):
                    rows = int(hdr.split(":", 1)[1].strip())
                elif hdr.startswith("# columns:"):
                    cols = int(hdr.split(":", 1)[1].strip())
                elif hdr.startswith("# ndims:"):
                    i += 1
                    dims = [int(x) for x in lines[i].split()]
                i += 1

            vals = []
            while i < n and not lines[i].startswith("# name:"):
                if lines[i] and not lines[i].startswith("#"):
                    vals.extend(float(tok) for tok in lines[i].split())
                i += 1

            if not vals:
                continue

            if "scalar" in var_type:
                data[name] = vals[0]
            elif dims is not None:
                data[name] = np.array(vals, dtype=float).reshape(dims, order="F")
            elif rows is not None and cols is not None:
                data[name] = np.array(vals, dtype=float).reshape((rows, cols), order="F")
            else:
                data[name] = np.array(vals, dtype=float)
        else:
            i += 1

    return data


def _load_mat_universal(filepath):
    """Loads MATLAB v5/v7 (.mat) via scipy, v7.3 (HDF5) via h5py, or Octave text .mat files."""
    try:
        return sio.loadmat(filepath, squeeze_me=True)
    except NotImplementedError:
        import h5py
        data = {}
        with h5py.File(filepath, "r") as f:
            for k in f.keys():
                if not k.startswith("#"):
                    data[k] = np.array(f[k]).T
        return data
    except ValueError:
        with open(filepath, "rb") as f:
            header = f.read(80)
        if b"Created by Octave" in header:
            return _parse_octave_text_mat(filepath)
        raise ValueError(f"Unrecognized .mat format in {filepath}. Header bytes: {header!r}")


def load_terrain_data(filepath=DATA_PATHS["terrain"]):
    """Loads empirical UWB drives (drives_data.mat) into the common DataFrame format."""
    resolved = _resolve_path(filepath)
    if resolved is None:
        return None

    mat = _load_mat_universal(resolved)
    events = np.atleast_1d(mat.get("events", []))
    no_shp = int(mat.get("no_ind", 16)) - 2
    dog_idx = no_shp

    dfs = []
    for evt in events:
        evt_id = int(evt)
        pos_key = f"pos_ev_{evt_id}"
        st_key = f"ev_st_{evt_id}"
        et_key = f"ev_et_{evt_id}"
        if pos_key not in mat or st_key not in mat or et_key not in mat:
            continue

        ev_st = np.atleast_1d(mat[st_key])
        ev_et = np.atleast_1d(mat[et_key])
        pos = mat[pos_key]
        vel = mat.get(f"vel_ev_{evt_id}", None)

        if pos.ndim == 3 and pos.shape[2] < pos.shape[0] and pos.shape[1] == 2:
            pos = np.transpose(pos, (2, 1, 0))
            if vel is not None:
                vel = np.transpose(vel, (2, 1, 0))

        for st, et in zip(ev_st, ev_et):
            sl = slice(int(st) - 1, int(et))
            dfs.append(trajectories_to_common_df(
                pos[:no_shp, :, sl],
                pos[dog_idx, :, sl],
                vel[:no_shp, :, sl] if vel is not None else None,
                vel[dog_idx, :, sl] if vel is not None else None,
                dt=0.1,
            ))

    if not dfs:
        return None
    return pd.concat(dfs, ignore_index=True)


def load_jadhav_data(filepath=DATA_PATHS["jadhav"]):
    """Loads Jadhav et al. MATLAB/Octave simulation output (.mat) into the common DataFrame format."""
    resolved = _resolve_path(filepath)
    if resolved is None:
        raise FileNotFoundError(f"Jadhav .mat file not found: {filepath}")

    mat = _load_mat_universal(resolved)
    dfs = []
    pos_keys = sorted([k for k in mat.keys() if k.startswith("pos_ev_")])

    if pos_keys:
        for k in pos_keys:
            pos = mat[k]
            vel = mat.get(k.replace("pos_ev_", "vel_ev_"), None)
            dfs.append(trajectories_to_common_df(
                pos[:-1, :, :],
                pos[-1, :, :],
                vel[:-1, :, :] if vel is not None else None,
                vel[-1, :, :] if vel is not None else None,
                dt=1.0,
            ))
    elif "pos_s" in mat and "pos_d" in mat:
        ps, pd_arr = mat["pos_s"], mat["pos_d"]
        vs = mat.get("vel_s", None)
        vd = mat.get("vel_d", None)
        if ps.ndim == 4:
            for r in range(ps.shape[3]):
                p_s_r = ps[:, :, :, r]
                p_d_r = pd_arr[:, :, r]
                if p_d_r.shape[0] != 2 and p_d_r.shape[1] == 2:
                    p_d_r = p_d_r.T

                v_s_r = vs[:, :, :, r] if vs is not None else None
                v_d_r = vd[:, :, r] if vd is not None else None
                if v_d_r is not None and v_d_r.shape[0] != 2 and v_d_r.shape[1] == 2:
                    v_d_r = v_d_r.T

                dfs.append(trajectories_to_common_df(p_s_r, p_d_r, v_s_r, v_d_r, dt=1.0))
        else:
            p_d_r = pd_arr.T if (pd_arr.shape[0] != 2 and pd_arr.shape[1] == 2) else pd_arr
            v_d_r = vd.T if (vd is not None and vd.shape[0] != 2 and vd.shape[1] == 2) else vd
            dfs.append(trajectories_to_common_df(ps, p_d_r, vs, v_d_r, dt=1.0))
    else:
        raise KeyError(f"Unrecognized array structure in {resolved}: {list(mat.keys())}")

    return pd.concat(dfs, ignore_index=True)


def load_java_data(metrics_root_or_files):
    """
    Loads all matching Java simulation runs (from a seed-free prefix such as
    'log/metrics_paper_2_dog' matching *_seed4*.csv, or an explicit list of paths).
    """
    resolved_files = _resolve_java_seed_files(metrics_root_or_files, seed_glob="*4*.csv")
    if not resolved_files:
        raise FileNotFoundError(f"No existing files found for: {metrics_root_or_files}")

    dfs = []
    for m_file in resolved_files:
        df_m = pd.read_csv(m_file)
        dt = float(np.median(np.diff(df_m["time_s"]))) if len(df_m) > 1 else 1.0

        t_file = m_file.replace("metrics_", "trajectories_")
        if os.path.exists(t_file):
            df_t = pd.read_csv(t_file)
            sheep_df = df_t[df_t["role"] == "sheep"].sort_values(["agent_id", "step"])
            dog_df = df_t[df_t["role"] == "dog"].sort_values("step")

            steps = sorted(sheep_df["step"].unique())
            sheep_ids = sorted(sheep_df["agent_id"].unique())
            n_s, n_t = len(sheep_ids), len(steps)

            pos_s = np.zeros((n_s, 2, n_t))
            vel_s = np.zeros((n_s, 2, n_t))
            for idx, sid in enumerate(sheep_ids):
                sub = sheep_df[sheep_df["agent_id"] == sid]
                pos_s[idx, 0, :] = sub["x"].values
                pos_s[idx, 1, :] = sub["y"].values
                vel_s[idx, 0, :] = sub["vx"].values
                vel_s[idx, 1, :] = sub["vy"].values

            if not dog_df.empty:
                dog_indexed = dog_df.set_index("step").reindex(steps)
                pos_d = np.vstack([dog_indexed["x"].values, dog_indexed["y"].values])
                vel_d = np.vstack([dog_indexed["vx"].values, dog_indexed["vy"].values])
            else:
                pos_d, vel_d = None, None

            df_common = trajectories_to_common_df(pos_s, pos_d, vel_s, vel_d, dt=dt)
            df_common["polarization"] = df_m["polarization"].values[: len(df_common)]
            df_common["cohesion"] = df_m["cohesion"].values[: len(df_common)]
            df_common["elongation"] = df_m["elongation"].values[: len(df_common)]
            dfs.append(df_common)
        else:
            out = pd.DataFrame(index=df_m.index)
            out["polarization"] = df_m["polarization"]
            out["cohesion"] = df_m["cohesion"]
            out["elongation"] = df_m["elongation"]
            out["dog_lateral"] = df_m["dog_lateral"]
            out["dist_dog_barycenter"] = np.hypot(df_m["dog_longitudinal"], df_m["dog_lateral"])
            out["bary_speed"] = df_m["bary_speed"] if "bary_speed" in df_m.columns else np.nan
            out["dist_dog_last_sheep"] = np.nan
            out["angle_diff_rad"] = np.nan
            dfs.append(out[COMMON_COLS])

    return pd.concat(dfs, ignore_index=True), len(resolved_files)


# ==============================================================================
# 3. SUMMARY STATISTICS & PLOTTING FUNCTIONS
# ==============================================================================
def print_core_summary(df, source_label="Java (with dog)"):
    """
    Prints <P>, <C>, and <E> formatted as '<X> = mean +- std' to the console.
    """
    print("\n" + "=" * 60)
    print(f"SUMMARY METRICS — {source_label}")
    print("=" * 60)
    for symbol, col in [("P", "polarization"), ("C", "cohesion"), ("E", "elongation")]:
        vals = df[col].dropna()
        print(f"<{symbol}> = {vals.mean():.4f} +- {vals.std():.4f}")
    print("=" * 60 + "\n")


def plot_pdf(series_dict, xlabel, value_range, output_name, bins=50):
    """
    Plots normalized Probability Density Functions (density=True) using solid lines
    for any number of traces and saves both .pdf and .png under `output_name`.
    """
    fig, ax = plt.subplots(figsize=(7.2, 4.8))
    colors = ["#1b9e77", "#d95f02", "#7570b3", "#e7298a", "#66a61e", "#e6ab02"]

    for i, (label, values) in enumerate(series_dict.items()):
        arr = np.asarray(values, dtype=float)
        arr = arr[np.isfinite(arr)]
        if arr.size == 0:
            continue

        counts, edges = np.histogram(arr, bins=bins, range=value_range, density=True)
        centers = 0.5 * (edges[:-1] + edges[1:])
        ax.plot(
            centers,
            counts,
            label=f"{label} ({arr.mean():.2f} $\\pm$ {arr.std():.2f})",
            color=colors[i % len(colors)],
            linestyle="-",
            linewidth=2.2,
        )

    ax.set_xlabel(xlabel, fontsize=12)
    ax.set_ylabel("Probability Density (PDF)", fontsize=12)
    ax.set_xlim(value_range)
    ax.grid(True, linestyle=":", alpha=0.5)
    ax.legend(frameon=False, fontsize=10)
    plt.tight_layout()

    save_figure(fig, output_name)


def plot_speed_cohesion_polarization_2d(
    df,
    output_name,
    speed_range=(0.0, 1.5),
    cohesion_range=(0.8, 12.5),
    # pol_range=(0.0, 1.0),
    bins=(60, 40),
):
    """
    Generates the 2D phase diagram (Cohesion C vs Speed of Barycenter):
    - Top: Cohesion C (m) vs Speed of Barycenter (m/s)
    # - Bottom: Polarization P vs Speed of Barycenter (m/s) [commented out]
    """
    clean = df[["bary_speed", "cohesion"]].dropna()
    # clean = df[["bary_speed", "cohesion", "polarization"]].dropna()
    if clean.empty:
        raise ValueError(
            "Columns 'bary_speed' and 'cohesion' are empty."
        )

    v = clean["bary_speed"].values
    c = clean["cohesion"].values
    # p = clean["polarization"].values

    cmap_red = LinearSegmentedColormap.from_list("white_red", ["#ffffff", "#ff6666", "#cc0000", "#660000"])
    # cmap_blue = LinearSegmentedColormap.from_list("white_blue", ["#ffffff", "#4da6ff", "#0059b3", "#001a4d"])

    fig, ax_top = plt.subplots(1, 1, figsize=(7.0, 3.6))
    # fig, (ax_top, ax_bot) = plt.subplots(2, 1, figsize=(7.0, 6.2), sharex=True)

    # Top panel: Cohesion vs Speed of Barycenter
    h_top, xedges, yedges_top = np.histogram2d(
        v, c, bins=bins, range=[speed_range, cohesion_range], density=True
    )
    im_top = ax_top.pcolormesh(xedges, yedges_top, h_top.T, cmap=cmap_red, shading="auto")
    ax_top.set_ylabel("Cohesion C (m)", fontsize=12)
    ax_top.set_xlabel("Speed of Barycenter (m/s)", fontsize=12)
    fig.colorbar(im_top, ax=ax_top, pad=0.02, label="Density")

    # # Bottom panel: Polarization vs Speed of Barycenter
    # h_bot, _, yedges_bot = np.histogram2d(
    #     v, p, bins=bins, range=[speed_range, pol_range], density=True
    # )
    # im_bot = ax_bot.pcolormesh(xedges, yedges_bot, h_bot.T, cmap=cmap_blue, shading="auto")
    # ax_bot.set_ylabel("Polarization P", fontsize=12)
    # ax_bot.set_xlabel("Speed of Barycenter (m/s)", fontsize=12)
    # fig.colorbar(im_bot, ax=ax_bot, pad=0.02, label="Density")

    ax_top.tick_params(direction="in", top=True, right=True)
    # for ax in (ax_top, ax_bot):
    #     ax.tick_params(direction="in", top=True, right=True)

    plt.tight_layout()
    save_figure(fig, output_name)


# ==============================================================================
# 4. TURNKEY MAIN PIPELINE (7 FIGURES + SUMMARY STATS)
# ==============================================================================
def _try_load_mat(label, loader_fn, path_arg):
    if _resolve_path(path_arg) is None:
        print(f"[SKIP] {label}: file not found ({path_arg})")
        return None
    df = loader_fn(path_arg)
    if df is None or df.empty:
        print(f"[SKIP] {label}: loaded 0 time steps")
        return None
    print(f"[OK]   {label}: loaded {len(df)} time steps")
    return df


def _try_load_java(label, root_prefix):
    files = _resolve_java_seed_files(root_prefix, seed_glob="*4*.csv")
    if not files:
        print(f"[SKIP] {label}: no files matching '{root_prefix}_seed4*.csv'")
        return None
    df, n_runs = load_java_data(files)
    print(f"[OK]   {label}: loaded {len(df)} time steps across {n_runs} run(s) (seeds 4*)")
    return df


def main():
    # --- Load empirical & MATLAB reference datasets ---
    df_terrain = _try_load_mat("Terrain", load_terrain_data, DATA_PATHS["terrain"])
    df_jadhav = _try_load_mat("Jadhav (.mat)", load_jadhav_data, DATA_PATHS["jadhav"])

    # --- Load Java Jadhav variants (seeds 42..46) ---
    df_jadhav_dog = _try_load_java("Java Jadhav (with dog)", DATA_PATHS["java_jadhav_dog"])
    df_jadhav_delay = _try_load_java("Java Jadhav (dog delay 300)", DATA_PATHS["java_jadhav_delay"])
    df_jadhav_no_dog = _try_load_java("Java Jadhav (no dog)", DATA_PATHS["java_jadhav_no_dog"])

    # --- Load Java + Ginelli variants (seeds 42..46) ---
    df_ginelli_dog = _try_load_java("Java Ginelli (with dog)", DATA_PATHS["java_ginelli_dog"])
    df_ginelli_delay = _try_load_java("Java Ginelli (dog delay 300)", DATA_PATHS["java_ginelli_delay"])
    df_ginelli_no_dog = _try_load_java("Java Ginelli (no dog)", DATA_PATHS["java_ginelli_no_dog"])

    # --- 1. Figures 1, 2, 3: Terrain vs Jadhav vs Java (with dog, seeds 42..46) for E, P, C ---
    dog_comparison = {
        k: v
        for k, v in [
            ("Terrain", df_terrain),
            ("Jadhav", df_jadhav),
            ("Java", df_jadhav_dog),
        ]
        if v is not None
    }

    if dog_comparison:
        plot_pdf(
            {k: v["elongation"] for k, v in dog_comparison.items()},
            xlabel="Elongation E",
            value_range=(-1.0, 1.0),
            output_name="comparison_pdf_E",
        )
        plot_pdf(
            {k: v["polarization"] for k, v in dog_comparison.items()},
            xlabel="Polarization P",
            value_range=(0.0, 1.0),
            output_name="comparison_pdf_P",
        )
        plot_pdf(
            {k: v["cohesion"] for k, v in dog_comparison.items()},
            xlabel="Cohesion C (m)",
            value_range=(0.0, 15.0),
            output_name="comparison_pdf_C",
        )

    # --- 2. Console summary: <P>, <C>, <E> = mean +- std for Java (standard with dog, seeds 4*) ---
    if df_jadhav_dog is not None:
        print_core_summary(df_jadhav_dog, source_label="Java (Jadhav with dog, seeds 4*)")

    # --- 3. Figure 4a: 2D phase diagram for pooled Jadhav 3 conditions (dog + delay_300 + no_dog) ---
    jadhav_3_dfs = [
        df for df in [df_jadhav_dog, df_jadhav_delay, df_jadhav_no_dog] if df is not None
    ]
    if jadhav_3_dfs:
        df_jadhav_pooled = pd.concat(jadhav_3_dfs, ignore_index=True)
        print(f"[INFO] 2D phase diagram Jadhav (3 conditions pooled): {len(df_jadhav_pooled)} samples")
        plot_speed_cohesion_polarization_2d(
            df_jadhav_pooled,
            output_name="CE_speed_barycenter_jadhav",
        )

    # --- 4. Figure 4b: 2D phase diagram for pooled Ginelli 3 conditions (dog + delay_300 + no_dog) ---
    ginelli_3_dfs = [
        df for df in [df_ginelli_dog, df_ginelli_delay, df_ginelli_no_dog] if df is not None
    ]
    if ginelli_3_dfs:
        df_ginelli_pooled = pd.concat(ginelli_3_dfs, ignore_index=True)
        print(f"[INFO] 2D phase diagram Ginelli (3 conditions pooled): {len(df_ginelli_pooled)} samples")
        plot_speed_cohesion_polarization_2d(
            df_ginelli_pooled,
            output_name="CE_speed_barycenter_ginelli",
        )

    # --- 5. Figures 5 & 6: Java (Jadhav, no dog) vs Java + Ginelli (no dog) for C and P ---
    no_dog_comparison = {
        k: v
        for k, v in [
            ("Java (Jadhav, no dog)", df_jadhav_no_dog),
            ("Java + Ginelli (no dog)", df_ginelli_no_dog),
        ]
        if v is not None
    }

    if no_dog_comparison:
        plot_pdf(
            {k: v["cohesion"] for k, v in no_dog_comparison.items()},
            xlabel="Cohesion C (m)",
            value_range=(0.0, 30.0),
            output_name="jadhav_ginelli_no_dog_C",
        )
        plot_pdf(
            {k: v["polarization"] for k, v in no_dog_comparison.items()},
            xlabel="Polarization P",
            value_range=(0.0, 1.0),
            output_name="jadhav_ginelli_no_dog_P",
        )


if __name__ == "__main__":
    main()