function createRiskFlagController(riskDetectionService) {
  return {
    async list(req, res, next) {
      try {
        const data = await riskDetectionService.listFlags(req.query);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async review(req, res, next) {
      try {
        const flag = await riskDetectionService.updateFlag(
          req.params.id,
          req.user,
          'REVIEWED',
          req.body?.note
        );
        return res.status(200).json({
          success: true,
          message: 'Risk flag marked as reviewed.',
          data: { flag },
        });
      } catch (err) {
        return next(err);
      }
    },

    async dismiss(req, res, next) {
      try {
        const flag = await riskDetectionService.updateFlag(
          req.params.id,
          req.user,
          'DISMISSED',
          req.body?.note
        );
        return res.status(200).json({
          success: true,
          message: 'Risk flag dismissed.',
          data: { flag },
        });
      } catch (err) {
        return next(err);
      }
    },

    async escalate(req, res, next) {
      try {
        const flag = await riskDetectionService.updateFlag(
          req.params.id,
          req.user,
          'ESCALATED',
          req.body?.note
        );
        return res.status(200).json({
          success: true,
          message: 'Risk flag escalated for further review.',
          data: { flag },
        });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = { createRiskFlagController };
