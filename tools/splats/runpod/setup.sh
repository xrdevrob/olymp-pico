#!/usr/bin/env bash
# Runs ON the Runpod pod (Linux + CUDA, e.g. the "RunPod PyTorch" template, >= 24 GB VRAM).
# Installs SPAG4d (panorama -> 3D Gaussian splats) with the DA360 and SHARP 360 generators.
#   bash setup.sh
set -euo pipefail
SPAG4D_COMMIT=19b95bac9988b799a1b6b0f48a91325ba61ce252   # pinned 2026-10-20
WORK=${WORK:-/workspace}
cd "$WORK"
if [ ! -d SPAG4d ]; then
  git clone https://github.com/cedarconnor/SPAG4d.git
fi
cd SPAG4d
git fetch -q origin && git checkout -q "$SPAG4D_COMMIT"
python -m venv .venv
source .venv/bin/activate
pip install -q --upgrade pip
pip install -q torch torchvision --index-url https://download.pytorch.org/whl/cu121
pip install -q -r requirements.txt plyfile
[ -d spag4d/da360_arch/DA360 ] || git clone -q https://github.com/Insta360-Research-Team/DA360 spag4d/da360_arch/DA360
git submodule update --init --recursive
python -m spag4d download-models
python -c "import torch; print('CUDA', torch.cuda.is_available(), torch.cuda.get_device_name(0))"
echo "SPAG4d ready in $WORK/SPAG4d"
